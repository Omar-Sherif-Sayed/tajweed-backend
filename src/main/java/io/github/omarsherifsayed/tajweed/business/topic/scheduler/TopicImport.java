package io.github.omarsherifsayed.tajweed.business.topic.scheduler;

import io.github.omarsherifsayed.tajweed.business.topic.scheduler.TopicManifest.Station;
import io.github.omarsherifsayed.tajweed.business.topic.scheduler.TopicManifest.Subject;
import io.github.omarsherifsayed.tajweed.business.topic.text.ExplanationWords;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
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
 * Writes the topics from {@link TopicManifest}: every row anew, in one transaction, at start and daily, as a book that is read
 * again or a sync may have changed the chapters they point to. The ayahs are found, never typed: those quoted in a station's
 * chapters by the marks of the texts themselves, and those whose explanation in «التفسير الميسر» names the subject or the station.
 * A station that finds none of its chapters is left out; a key that is not found is told in the log, and so are texts that are not
 * all in their chapter.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TopicImport {

    /** «التفسير الميسر» among the Quran Foundation's tafsirs. */
    static final int MUYASSAR = 16;

    /** Holds two instances that start together apart. */
    private static final int LOCK = 54_2026;

    /** The longest passage taken: a mark over more ayahs names a surah, it does not quote. */
    private static final int LONGEST = 7;

    /** How sunnah.com marks a passage in a text, and how it links one in a title. */
    private static final Pattern QUOTED = Pattern.compile("\\[quran sura=\"(\\d+)\" aya_start=\"(\\d+)\" aya_end=\"(\\d+)\"]"
            + "|quran\\.com/(\\d+)/(\\d+)(?:-(\\d+))?");

    /** The key of some texts of a scholar's chapter. */
    private static final Pattern TEXTS = Pattern.compile("([A-Z_]+/\\d+):(\\d+)(?:-(\\d+))?");

    /** The texts of a chapter of sunnah.com in the order they are read: its title, its opening words, its hadiths. */
    private static final String THEIR_TEXTS = "select text from (select 0 a, 0 b, chapter_title text from sunnah_chapter_text "
            + "where chapter_id = ? and language = 'ar' union all select 1, 0, intro from sunnah_chapter_text where chapter_id = ? "
            + "and language = 'ar' union all select 2, h.position, t.body from sunnah_hadith h join sunnah_hadith_text t "
            + "on t.hadith_id = h.pk_id and t.language = 'ar' where h.chapter_id = ?) x where text is not null order by a, b";

    /** The database. */
    private final JdbcTemplate jdbc;

    /** Finds the chapters. */
    private final ChapterKeys keys;

    /** Replaces the rows in one transaction. */
    private final TransactionTemplate transaction;

    /**
     * A passage of the Quran.
     *
     * @param surah the surah
     * @param from  the first ayah
     * @param to    the last ayah
     */
    record Passage(int surah, int from, int to) {

        /**
         * Reads a passage of the list.
         *
         * @param key {@code 83:4-6}, or {@code 22:1} for one ayah
         * @return the passage
         */
        static Passage of(String key) {
            int[] n = Pattern.compile("\\D").splitAsStream(key).mapToInt(Integer::parseInt).toArray();
            return new Passage(n[0], n[1], n[n.length - 1]);
        }

        /**
         * Whether another passage lies inside this one.
         *
         * @param p the other
         * @return {@code true} when it does, or is the same
         */
        boolean holds(Passage p) {
            return surah == p.surah && from <= p.from && to >= p.to;
        }
    }

    /**
     * A chapter of a station.
     *
     * @param chapter the chapter
     * @param from    the first of its texts meant, or {@code null} for the whole chapter
     * @param to      the last of them, or {@code null}
     */
    private record Place(ChapterKeys.Found chapter, Integer from, Integer to) {
    }

    /**
     * An explanation.
     *
     * @param passage the ayahs it explains together
     * @param plain   its plain words
     * @param letters its letters
     */
    private record Explanation(Passage passage, String plain, String letters) {
    }

    /**
     * Writes them once the application has started, after the private books are read.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        run(TopicManifest.read());
    }

    /**
     * Writes them again daily, on one instance only.
     */
    @Scheduled(cron = "${tajweed.topics.cron}", zone = "UTC")
    @SchedulerLock(name = "topics", lockAtLeastFor = "PT5M", lockAtMostFor = "PT30M")
    public void daily() {
        run(TopicManifest.read());
    }

    /**
     * Writes every row anew. When something fails the rows stay as they were, and the log tells it.
     *
     * @param manifest the groups and the subjects
     */
    void run(TopicManifest manifest) {
        try {
            transaction.executeWithoutResult(status -> write(manifest));
        } catch (RuntimeException e) {
            log.error("The topics were not written", e);
        }
    }

    /**
     * Writes the groups, the subjects with their stations, then the links between them.
     *
     * @param manifest the groups and the subjects
     */
    private void write(TopicManifest manifest) {
        jdbc.query("select pg_advisory_xact_lock(?)", rs -> { }, LOCK);
        jdbc.update("delete from topic");
        jdbc.update("delete from topic_group");
        Map<String, Integer> groups = new HashMap<>();
        for (TopicManifest.Group g : manifest.groups()) {
            groups.put(g.code(), groups.size() + 1);
            jdbc.update("insert into topic_group (pk_id, code, position, name_ar) values (?, ?, ?, ?)", groups.get(g.code()),
                    g.code(), groups.get(g.code()), g.nameAr());
        }
        Map<String, Integer> topics = new HashMap<>();
        Map<String, Integer> inGroup = new HashMap<>();
        for (Subject t : manifest.topics()) {
            topics.put(t.code(), topics.size() + 1);
            jdbc.update("insert into topic (pk_id, group_id, code, position, name_ar, status) values (?, ?, ?, ?, ?, ?)",
                    topics.get(t.code()), groups.get(t.group()), t.code(), inGroup.merge(t.group(), 1, Integer::sum), t.nameAr(),
                    t.status());
        }
        List<Explanation> explanations = explanations();
        for (Subject t : manifest.topics()) {
            write(t, topics, explanations, manifest.marks());
        }
        log.info("Topics written: {} subjects, {} stations, {} chapters, {} passages", topics.size(), count("topic_station"),
                count("topic_station_chapter"), count("topic_ayah"));
    }

    /**
     * Writes a subject's stations, passages and links.
     *
     * @param t            the subject
     * @param topics       code → key of the subjects
     * @param explanations the explanations
     * @param marks        the marks that name another ayah than the one written, by the chapter's key
     */
    private void write(Subject t, Map<String, Integer> topics, List<Explanation> explanations, Map<String, Map<String, String>> marks) {
        int topic = topics.get(t.code());
        int position = 0;
        Set<Passage> all = new HashSet<>();
        for (Station s : t.stations()) {
            List<Place> chapters = new ArrayList<>();
            List<Passage> quoted = new ArrayList<>();
            if (s.quoted() != null) {
                s.quoted().forEach(q -> quoted.add(Passage.of(q)));
            }
            for (String key : s.chapters()) {
                Optional<Place> found = place(key);
                if (found.isEmpty()) {
                    log.warn("Topic {}, «{}»: {} is not found", t.code(), s.title(), key);
                    continue;
                }
                chapters.add(found.get());
                ChapterKeys.Found chapter = found.get().chapter();
                switch (chapter.shelf()) {
                    case SUNNAH -> quoted.addAll(theirs(chapter.id(), marks.getOrDefault(key, Map.of())));
                    case HADITH -> quoted.addAll(ours(chapter.id()));
                    // a scholar's chapter is long and quotes in passing: its ayahs are read in their place there
                    case BOOK -> { }
                }
            }
            List<Passage> named = named(s.tafsir(), s.tafsirExcept(), explanations);
            if (chapters.isEmpty()) {
                continue;
            }
            Integer station = jdbc.queryForObject("insert into topic_station (topic_id, position, title) values (?, ?, ?) "
                    + "returning pk_id", Integer.class, topic, ++position, s.title());
            int n = 0;
            for (Place p : chapters) {
                jdbc.update("insert into topic_station_chapter (station_id, position, item_from, item_to, "
                        + p.chapter().shelf().name().toLowerCase(Locale.ROOT) + "_chapter_id) values (?, ?, ?, ?, ?)", station, ++n,
                        p.from(), p.to(), p.chapter().id());
            }
            List<Passage> kept = distinct(quoted);
            all.addAll(kept);
            write(topic, station, kept, null);
            write(topic, station, named, MUYASSAR);
            links(topic, station, s.links(), topics);
        }
        write(topic, null, named(t.tafsir(), null, explanations), MUYASSAR);
        links(topic, null, t.links(), topics);
        if (t.opening() != null) {
            Passage opening = Passage.of(t.opening());
            if (all.stream().anyMatch(p -> p.holds(opening))) {
                write(topic, null, List.of(opening), null);
            } else {
                log.warn("Topic {}: its opening {} is not quoted in its chapters", t.code(), t.opening());
            }
        }
    }

    /**
     * Finds a chapter of the list, or some texts of a scholar's chapter.
     *
     * @param key the chapter's key; for texts, their places after it ({@code NUZHAT_IDRISI/5:11-12}, or {@code NUZHAT_IDRISI/9:3})
     * @return the place, or empty when the chapter is not stored or does not hold them all
     */
    private Optional<Place> place(String key) {
        Matcher m = TEXTS.matcher(key);
        if (!m.matches()) {
            return keys.find(key).map(c -> new Place(c, null, null));
        }
        int from = Integer.parseInt(m.group(2));
        int to = m.group(3) == null ? from : Integer.parseInt(m.group(3));
        return keys.find(m.group(1)).filter(c -> to >= from && jdbc.queryForObject("select count(*) from book_item where chapter_id = ? "
                + "and position between ? and ?", Integer.class, c.id(), from, to) == to - from + 1).map(c -> new Place(c, from, to));
    }

    /**
     * Writes passages.
     *
     * @param topic    the subject
     * @param station  the station, or {@code null} for the whole subject
     * @param passages the passages, in the order they are shown
     * @param tafsir   the book whose explanation names it, or {@code null} for passages quoted in the chapters
     */
    private void write(int topic, Integer station, List<Passage> passages, Integer tafsir) {
        for (Passage p : passages) {
            jdbc.update("insert into topic_ayah (topic_id, station_id, surah_id, ayah_from, ayah_to, kind, tafsir_id) "
                    + "values (?, ?, ?, ?, ?, ?, ?)", topic, station, p.surah(), p.from(), p.to(),
                    tafsir == null ? "CHAPTER" : "TAFSIR", tafsir);
        }
    }

    /**
     * Writes links.
     *
     * @param topic   the subject
     * @param station the station, or {@code null}
     * @param codes   the subjects linked, or {@code null}
     * @param topics  code → key of the subjects
     */
    private void links(int topic, Integer station, List<String> codes, Map<String, Integer> topics) {
        int n = 0;
        for (String code : codes == null ? List.<String>of() : codes) {
            jdbc.update("insert into topic_link (topic_id, station_id, linked_topic_id, position) values (?, ?, ?, ?)", topic,
                    station, topics.get(code), ++n);
        }
    }

    /**
     * The passages a chapter of sunnah.com quotes, by the marks of its texts.
     *
     * @param chapter its row
     * @param meant   the marks of the chapter that name another ayah than the one written, each to the one written
     * @return the passages, in the order they are quoted
     */
    private List<Passage> theirs(int chapter, Map<String, String> meant) {
        List<Passage> list = new ArrayList<>();
        for (String text : jdbc.queryForList(THEIR_TEXTS, String.class, chapter, chapter, chapter)) {
            Matcher m = QUOTED.matcher(text);
            while (m.find()) {
                int g = m.group(1) != null ? 1 : 4;
                int from = Integer.parseInt(m.group(g + 1));
                int to = m.group(g + 2) == null ? from : Integer.parseInt(m.group(g + 2));
                String mark = m.group(g) + ':' + from + (to == from ? "" : "-" + to);
                list.add(meant.containsKey(mark) ? Passage.of(meant.get(mark)) : new Passage(Integer.parseInt(m.group(g)), from, to));
            }
        }
        return list.stream().filter(this::exists).toList();
    }

    /**
     * Whether a marked passage is one: its ayahs are in the surah, and it is not longer than a quotation.
     *
     * @param p the passage
     * @return {@code true} when it is
     */
    private boolean exists(Passage p) {
        return p.to() >= p.from() && p.to() - p.from() < LONGEST && jdbc.queryForObject("select count(*) from ayah "
                + "where surah_id = ? and number_in_surah in (?, ?)", Integer.class, p.surah(), p.from(), p.to())
                == (p.from() == p.to() ? 1 : 2);
    }

    /**
     * The passages a chapter of the other books quotes, as their import placed them.
     *
     * @param chapter its row
     * @return the passages, in the order they are quoted
     */
    private List<Passage> ours(int chapter) {
        return jdbc.query("select q.surah_id, q.ayah_from, q.ayah_to from hadith_quran_passage q join hadith_item i "
                + "on i.pk_id = q.item_id where i.chapter_id = ? order by i.position, q.occurrence",
                (rs, n) -> new Passage(rs.getInt(1), rs.getInt(2), rs.getInt(3)), chapter);
    }

    /**
     * Passages without those that lie inside another.
     *
     * @param passages the passages
     * @return those left, each at its first place
     */
    static List<Passage> distinct(List<Passage> passages) {
        List<Passage> once = passages.stream().distinct().toList();
        return once.stream().filter(p -> once.stream().noneMatch(o -> !o.equals(p) && o.holds(p))).toList();
    }

    /**
     * The passages whose explanation holds some words. Neighbours that share one explanation are one passage.
     *
     * @param words        a pattern of the words, or {@code null}
     * @param except       the ayahs left out, by the first of each passage, or {@code null}
     * @param explanations the explanations, in the order of the mushaf
     * @return the passages, in the order of the mushaf
     */
    private static List<Passage> named(String words, List<String> except, List<Explanation> explanations) {
        List<Passage> list = new ArrayList<>();
        if (words == null) {
            return list;
        }
        Pattern pattern = Pattern.compile(words);
        String before = null;
        for (Explanation e : explanations) {
            Passage p = e.passage();
            if (!pattern.matcher(e.plain()).find() || (except != null && except.contains(p.surah() + ":" + p.from()))) {
                before = null;
                continue;
            }
            Passage last = list.isEmpty() ? null : list.getLast();
            if (e.letters().equals(before) && last.surah() == p.surah() && last.to() + 1 == p.from()) {
                list.set(list.size() - 1, new Passage(p.surah(), last.from(), p.to()));
            } else {
                list.add(p);
            }
            before = e.letters();
        }
        return list;
    }

    /**
     * The explanations of «التفسير الميسر».
     *
     * @return the explanations, in the order of the mushaf; none when it was not fetched yet
     */
    private List<Explanation> explanations() {
        return jdbc.query("select a.surah_id, a.number_in_surah, z.number_in_surah, t.text from tafsir_text t "
                + "join ayah a on a.pk_id = t.ayah_id join ayah z on z.pk_id = t.ayah_to_id and z.surah_id = a.surah_id "
                + "where t.tafsir_id = ? order by t.ayah_id", (rs, n) -> new Explanation(
                new Passage(rs.getInt(1), rs.getInt(2), rs.getInt(3)), ExplanationWords.plain(rs.getString(4)),
                ExplanationWords.letters(rs.getString(4))), MUYASSAR);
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
