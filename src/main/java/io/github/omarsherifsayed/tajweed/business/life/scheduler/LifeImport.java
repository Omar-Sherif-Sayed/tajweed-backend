package io.github.omarsherifsayed.tajweed.business.life.scheduler;

import io.github.omarsherifsayed.tajweed.business.life.scheduler.LifeManifest.Group;
import io.github.omarsherifsayed.tajweed.business.life.scheduler.LifeManifest.Life;
import io.github.omarsherifsayed.tajweed.business.life.scheduler.LifeManifest.Link;
import io.github.omarsherifsayed.tajweed.business.life.service.LifePart;
import io.github.omarsherifsayed.tajweed.business.topic.scheduler.ChapterKeys;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Writes the Lives from {@link LifeManifest}, and who learnt from whom from {@link TeacherManifest}: every row anew, in one transaction, at start and daily, as a book that is read again or a sync
 * may have changed the chapters they point to. A key that is not found is told in the log and left out; an event or a Companion that
 * finds none of its chapters is left out too. A date is kept only when its words stand in its chapter.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LifeImport {

    /** Holds two instances that start together apart. */
    private static final int LOCK = 55_2026;

    /** Between the parts of a name's ayah: {@code 3:84x2}. */
    private static final Pattern BETWEEN = Pattern.compile("[:x]");

    /** The database. */
    private final JdbcTemplate jdbc;

    /** Finds the chapters. */
    private final ChapterKeys keys;

    /** Replaces the rows in one transaction. */
    private final TransactionTemplate transaction;

    /**
     * A chapter of a life that was found.
     *
     * @param key   its key in the list
     * @param found its row
     */
    private record Placed(String key, ChapterKeys.Found found) {
    }

    /**
     * Writes them once the application has started, after the private books are read.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        run(LifeManifest.read(), TeacherManifest.read());
    }

    /**
     * Writes them again daily, on one instance only.
     */
    @Scheduled(cron = "${tajweed.lives.cron}", zone = "UTC")
    @SchedulerLock(name = "lives", lockAtLeastFor = "PT5M", lockAtMostFor = "PT30M")
    public void daily() {
        run(LifeManifest.read(), TeacherManifest.read());
    }

    /**
     * Writes every row anew. When something fails the rows stay as they were, and the log tells it.
     *
     * @param manifest the groups and the lives
     * @param teachers who learnt from whom
     */
    void run(LifeManifest manifest, TeacherManifest teachers) {
        try {
            transaction.executeWithoutResult(status -> {
                Map<LifePart, Map<String, Integer>> lives = write(manifest);
                teachers(teachers, lives);
            });
        } catch (RuntimeException e) {
            log.error("The Lives were not written", e);
        }
    }

    /**
     * Writes the groups, the lives with what they hold, then the kinships between them.
     *
     * @param manifest the groups and the lives
     * @return the lives' rows by part and code
     */
    private Map<LifePart, Map<String, Integer>> write(LifeManifest manifest) {
        jdbc.query("select pg_advisory_xact_lock(?)", rs -> { }, LOCK);
        jdbc.update("delete from life");
        jdbc.update("delete from life_group");
        Map<LifePart, Map<String, Integer>> groups = new EnumMap<>(LifePart.class);
        Map<Integer, Integer> members = new HashMap<>();
        int id = 0;
        for (Group g : manifest.groups()) {
            Map<String, Integer> own = groups.computeIfAbsent(g.part(), k -> new HashMap<>());
            own.put(g.code(), ++id);
            jdbc.update("insert into life_group (pk_id, part, code, position, name_ar, chapter_from, chapter_to) values (?, ?, ?, ?, ?, ?, ?)",
                    id, g.part().name(), g.code(), own.size(), g.nameAr(), g.from(), g.to());
            hadiths(id, g);
        }
        Map<LifePart, Map<String, Integer>> lives = new EnumMap<>(LifePart.class);
        id = 0;
        for (Life l : manifest.lives()) {
            List<Placed> chapters = found(l);
            if (chapters.isEmpty() && (l.part() == LifePart.SEERAH || l.part() == LifePart.COMPANION)) {
                continue;
            }
            Map<String, Integer> own = lives.computeIfAbsent(l.part(), k -> new HashMap<>());
            own.put(l.code(), ++id);
            jdbc.update("insert into life (pk_id, part, code, position, name_ar, died_ah, status) values (?, ?, ?, ?, ?, ?, ?)", id,
                    l.part().name(), l.code(), own.size(), l.nameAr(), l.diedAh(), l.status());
            for (String code : l.groups()) {
                Integer group = Objects.requireNonNull(groups.getOrDefault(l.part(), Map.of()).get(code), () -> l.code() + ": no group " + code);
                jdbc.update("insert into life_group_member (group_id, life_id, position) values (?, ?, ?)", group, id,
                        members.merge(group, 1, Integer::sum));
            }
            chapters(id, l, chapters);
            ayahs(id, l);
            books(id, l);
        }
        for (Life l : manifest.lives()) {
            for (Link k : Optional.ofNullable(l.links()).orElse(List.of())) {
                int[] at = numbers(k.ayah());
                jdbc.update("insert into life_link (life_id, linked_life_id, kind, surah_id, ayah) values (?, ?, ?, ?, ?)",
                        lives.get(l.part()).get(l.code()), lives.get(l.part()).get(k.to()), k.kind(), at[0], at[1]);
            }
        }
        log.info("Lives written: {} lives, {} chapters, {} ayahs, {} books", id, count("life_chapter"), count("life_ayah"), count("life_book"));
        return lives;
    }

    /**
     * Writes who learnt from whom, each with the sentence of the book that says so, cut by its words. A link whose book or life is not here
     * is left out and told in the log.
     *
     * @param manifest the links
     * @param lives    the lives' rows by part and code
     */
    private void teachers(TeacherManifest manifest, Map<LifePart, Map<String, Integer>> lives) {
        int left = 0;
        for (TeacherManifest.Link l : manifest.links()) {
            Integer student = row(lives, l.student());
            Integer teacher = row(lives, l.teacher());
            String[] at = l.place().split("[/:]");
            List<Map<String, Object>> item = jdbc.queryForList("select b.pk_id, i.text from book_item i join book_chapter c on c.pk_id = i.chapter_id "
                    + "join book b on b.pk_id = c.book_id where b.code = ? and c.position = ? and i.position = ?", at[0], Integer.valueOf(at[1]),
                    Integer.valueOf(at[2]));
            if (student == null || teacher == null || item.isEmpty()) {
                left++;
                continue;
            }
            List<String> words = List.of(item.getFirst().get("text").toString().strip().split("\\s+"));
            jdbc.update("insert into life_teacher (student_id, teacher_id, manner, book_id, chapter, item, quote) values (?, ?, ?, ?, ?, ?, ?)", student,
                    teacher, l.manner(), item.getFirst().get("pk_id"), Integer.valueOf(at[1]), Integer.valueOf(at[2]),
                    String.join(" ", words.subList(l.words().getFirst() - 1, l.words().getLast())));
        }
        log.info("Teachers written: {} links, {} left out", count("life_teacher"), left);
    }

    /**
     * The row of a life.
     *
     * @param lives the lives' rows by part and code
     * @param key   its key: {@code SCHOLAR/nafi}
     * @return its row, or {@code null}
     */
    private static Integer row(Map<LifePart, Map<String, Integer>> lives, String key) {
        String[] k = key.split("/");
        return lives.getOrDefault(LifePart.valueOf(k[0]), Map.of()).get(k[1]);
    }

    /**
     * The chapters of a life that are stored.
     *
     * @param l the life
     * @return the chapters, in the list's order
     */
    private List<Placed> found(Life l) {
        List<Placed> placed = new ArrayList<>();
        for (String key : Optional.ofNullable(l.chapters()).orElse(List.of())) {
            keys.find(key).ifPresentOrElse(f -> placed.add(new Placed(key, f)),
                    () -> log.warn("Life {}: the chapter {} is not found", l.code(), key));
        }
        return placed;
    }

    /**
     * Writes the hadiths a group opens with.
     *
     * @param group its row
     * @param g     the group
     */
    private void hadiths(int group, Group g) {
        int n = 0;
        for (String key : Optional.ofNullable(g.hadiths()).orElse(List.of())) {
            String[] k = key.split("/");
            List<Integer> found = jdbc.queryForList("select h.pk_id from sunnah_hadith h join sunnah_collection c on c.pk_id = h.collection_id "
                    + "where c.name = ? and h.hadith_number = ? order by h.pk_id limit 1", Integer.class, k[0], k[1]);
            if (found.isEmpty()) {
                log.warn("Lives, group {}: the hadith {} is not found", g.code(), key);
            } else {
                jdbc.update("insert into life_group_hadith (group_id, position, sunnah_hadith_id) values (?, ?, ?)", group, ++n, found.getFirst());
            }
        }
    }

    /**
     * Writes the chapters of a life.
     *
     * @param life     its row
     * @param l        the life
     * @param chapters its chapters found
     */
    private void chapters(int life, Life l, List<Placed> chapters) {
        Map<String, String> dates = Optional.ofNullable(l.dates()).orElse(Map.of());
        int n = 0;
        for (Placed c : chapters) {
            String date = dates.get(c.key());
            if (date != null && !stands(date, c.found())) {
                log.warn("Life {}: the words of its date are not in the chapter {}", l.code(), c.key());
                date = null;
            }
            jdbc.update("insert into life_chapter (life_id, position, " + c.found().shelf().name().toLowerCase(Locale.ROOT)
                    + "_chapter_id, date_words) values (?, ?, ?, ?)", life, ++n, c.found().id(), date);
        }
    }

    /**
     * Whether some words stand in a scholar's chapter.
     *
     * @param words   the words
     * @param chapter the chapter
     * @return {@code true} when its title or its text has them
     */
    private boolean stands(String words, ChapterKeys.Found chapter) {
        return chapter.shelf() == ChapterKeys.Shelf.BOOK && jdbc.queryForList("select title from book_chapter where pk_id = ? union all "
                + "select text from book_chapter where pk_id = ? and text is not null union all select text from book_item where chapter_id = ?",
                String.class, chapter.id(), chapter.id(), chapter.id()).stream()
                .anyMatch(t -> t.replaceAll("\\s+", " ").contains(words));
    }

    /**
     * Writes the ayahs a prophet's name stands in.
     *
     * @param life its row
     * @param l    the life
     */
    private void ayahs(int life, Life l) {
        for (String name : Optional.ofNullable(l.names()).orElse(List.of())) {
            int[] n = numbers(name);
            jdbc.update("insert into life_ayah (life_id, surah_id, ayah, times) values (?, ?, ?, ?)", life, n[0], n[1], n.length > 2 ? n[2] : 1);
        }
    }

    /**
     * Writes a scholar's books.
     *
     * @param life its row
     * @param l    the life
     */
    private void books(int life, Life l) {
        int n = 0;
        for (String key : Optional.ofNullable(l.books()).orElse(List.of())) {
            boolean written = false;
            for (String[] shelf : new String[][] {{"sunnah_collection_id", "sunnah_collection", "name"}, {"hadith_book_id", "hadith_book", "code"},
                {"book_id", "book", "code"}, {"tafsir_id", "tafsir", "pk_id::text"}}) {
                List<Integer> found = jdbc.queryForList("select pk_id from " + shelf[1] + " where " + shelf[2] + " = ?", Integer.class, key);
                if (!found.isEmpty()) {
                    jdbc.update("insert into life_book (life_id, position, " + shelf[0] + ") values (?, ?, ?)", life, ++n, found.getFirst());
                    written = true;
                    break;
                }
            }
            if (!written) {
                log.warn("Life {}: the book {} is not found", l.code(), key);
            }
        }
    }

    /**
     * The numbers of an ayah in the list.
     *
     * @param key {@code 2:31} or {@code 3:84x2}
     * @return the surah, the ayah, and how many times when it is told
     */
    static int[] numbers(String key) {
        return BETWEEN.splitAsStream(key).mapToInt(Integer::parseInt).toArray();
    }

    /**
     * How many rows a table has.
     *
     * @param table the table
     * @return its rows
     */
    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
