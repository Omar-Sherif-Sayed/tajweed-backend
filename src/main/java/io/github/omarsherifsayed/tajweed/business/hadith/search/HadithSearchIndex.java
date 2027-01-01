package io.github.omarsherifsayed.tajweed.business.hadith.search;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import io.github.omarsherifsayed.tajweed.business.text.search.SearchWords;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The hadiths in memory, tidied for the search ({@link SearchWords}): sunnah.com's in Arabic and in English, then those of the
 * other books in Arabic, in the order of the collections and of each book. A search reads them all, which takes a few hundredths of a second; the
 * same search in the database takes four seconds. About 45 MB. Read from the database when the application starts, and
 * again after a sync has finished or a book was read.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HadithSearchIndex {

    /** The digits and the end of a number typed alone. */
    private static final String DIGITS = "[0-9]{1,6}";

    /** The database. */
    private final JdbcTemplate jdbc;

    /** What is searched now, or {@code null} before the first reading. */
    private volatile Snapshot snapshot;

    /**
     * A book of a collection.
     *
     * @param collection the collection's name
     * @param titleAr    its Arabic title
     * @param titleEn    its English title
     * @param book       the book
     * @param names      the book's names, tidied
     * @param own        whether it is not sunnah.com's: its hadiths are rows of {@code hadith_item}
     */
    public record Place(String collection, String titleAr, String titleEn, DtoHadithBook book, List<String> names,
                        boolean own) {
    }

    /**
     * A hadith found.
     *
     * @param id    its row
     * @param place its book
     */
    public record Hit(int id, Place place) {
    }

    /**
     * What a search found.
     *
     * @param hits   the hadiths of the page: the words together first, then the others, each in the books' order
     * @param total  the hadiths found
     * @param counts collection → the hadiths found in it, whatever collection was chosen
     * @param books  the books whose name answers the search
     */
    public record Found(List<Hit> hits, int total, Map<String, Integer> counts, List<Place> books) {
    }

    /**
     * A hadith as it is searched.
     *
     * @param id      its row
     * @param place   its book
     * @param numbers its number's digits, each between spaces («8a» is {@code " 8 "})
     * @param arabic  its Arabic text, tidied
     * @param english its English text, tidied
     */
    private record Entry(int id, Place place, String numbers, String arabic, String english) {
    }

    /**
     * One reading of the database.
     *
     * @param sync    the sync it was read after
     * @param own     the books that are not sunnah.com's, with their checksums
     * @param entries the hadiths
     * @param places  the books
     */
    private record Snapshot(String sync, String own, List<Entry> entries, List<Place> places) {
    }

    /**
     * Reads the hadiths once the application is ready, beside it, so that the first search does not wait.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        Thread.ofVirtual().name("hadith-search-index").start(() -> {
            try {
                current();
            } catch (RuntimeException e) {
                log.warn("The hadith search index was not read at the start: {}", e.toString());
            }
        });
    }

    /**
     * Searches the hadiths.
     *
     * @param query      words in Arabic or in English, or a hadith's number
     * @param collection the collection searched in, or {@code null} for all
     * @param book       the number of its book searched in, or {@code null} for all
     * @param page       the page, from 0
     * @param size       the page's size
     * @return what was found
     */
    public Found search(String query, String collection, String book, int page, int size) {
        List<String> words = SearchWords.words(query);
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (words.isEmpty()) {
            return new Found(List.of(), 0, counts, List.of());
        }
        Snapshot now = current();
        boolean number = words.size() == 1 && words.getFirst().matches(DIGITS);
        boolean arabic = SearchWords.isArabic(String.join(" ", words));
        String digits = " " + words.getFirst() + " ";
        List<Hit> together = new ArrayList<>();
        List<Hit> others = new ArrayList<>();
        for (Entry e : now.entries()) {
            boolean chosen = collection == null || e.place().collection().equals(collection);
            if (book != null && !(chosen && e.place().book().number().equals(book))) {
                continue;
            }
            int match = number
                    ? e.numbers().contains(digits) ? SearchWords.TOGETHER : SearchWords.NONE
                    : SearchWords.match(arabic ? e.arabic() : e.english(), words);
            if (match == SearchWords.NONE) {
                continue;
            }
            counts.merge(e.place().collection(), 1, Integer::sum);
            if (chosen) {
                (match == SearchWords.TOGETHER ? together : others).add(new Hit(e.id(), e.place()));
            }
        }
        together.addAll(others);
        List<Place> books = book != null || number ? List.of() : now.places().stream()
                .filter(p -> collection == null || p.collection().equals(collection))
                .filter(p -> p.names().stream().anyMatch(n -> SearchWords.match(n, words) != SearchWords.NONE)).toList();
        return new Found(together.stream().skip((long) page * size).limit(size).toList(), together.size(), counts, books);
    }

    /**
     * Reads the database again at the next search.
     */
    public void forget() {
        snapshot = null;
    }

    /**
     * What is searched now: read again when a sync has finished since, not while one is running; and when the books that
     * are not sunnah.com's have changed.
     *
     * @return the hadiths and the books
     */
    private Snapshot current() {
        Snapshot now = snapshot;
        String sync = jdbc.query("select status, last_finished_at from content_sync where code = 'SUNNAH_COM'",
                rs -> rs.next() ? rs.getString(1) + " " + rs.getString(2) : "");
        String own = jdbc.queryForObject("select coalesce(string_agg(code || sha256, ' ' order by pk_id), '') from hadith_book",
                String.class);
        if (now != null && now.own().equals(own) && (Objects.equals(now.sync(), sync) || sync.startsWith("RUNNING"))) {
            return now;
        }
        synchronized (this) {
            if (snapshot == null || snapshot == now) {
                snapshot = read(sync, own);
            }
            return snapshot;
        }
    }

    /**
     * Reads the hadiths and tidies them.
     *
     * @param sync the last sync
     * @param own  the books that are not sunnah.com's
     * @return the reading
     */
    private Snapshot read(String sync, String own) {
        long start = System.nanoTime();
        Map<Integer, Place> places = new LinkedHashMap<>();
        jdbc.query("select b.pk_id, c.name, "
                + "(select title from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'ar'), "
                + "(select title from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'en'), "
                + "b.book_number, "
                + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'ar'), "
                + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'en'), "
                + "b.hadith_start_number, b.hadith_end_number, "
                + "(select count(*) from sunnah_hadith h where h.book_id = b.pk_id) "
                + "from sunnah_book b join sunnah_collection c on c.pk_id = b.collection_id "
                + "order by c.position, b.position", rs -> {
                    DtoHadithBook book = new DtoHadithBook(rs.getString(5), rs.getString(6), rs.getString(7),
                            (Integer) rs.getObject(8), (Integer) rs.getObject(9), rs.getInt(10));
                    if (book.hadithCount() > 0) {
                        places.put(rs.getInt(1), new Place(rs.getString(2), rs.getString(3), rs.getString(4), book,
                                Arrays.asList(book.nameAr(), book.nameEn()).stream().filter(Objects::nonNull)
                                        .map(SearchWords::plain).toList(), false));
                    }
                });
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<Integer, Place> p : places.entrySet()) {
            Map<Integer, String[]> texts = new HashMap<>();
            jdbc.query("select t.hadith_id, t.language, t.body from sunnah_hadith_text t "
                    + "join sunnah_hadith h on h.pk_id = t.hadith_id where h.book_id = ? and t.language in ('ar', 'en')",
                    rs -> {
                        texts.computeIfAbsent(rs.getInt(1), k -> new String[] {"", ""})["ar".equals(rs.getString(2)) ? 0 : 1]
                                = SearchWords.plain(rs.getString(3));
                    }, p.getKey());
            jdbc.query("select pk_id, hadith_number from sunnah_hadith where book_id = ? order by position", rs -> {
                String[] bodies = texts.getOrDefault(rs.getInt(1), new String[] {"", ""});
                entries.add(new Entry(rs.getInt(1), p.getValue(),
                        " " + rs.getString(2).replaceAll("[^0-9]+", " ").strip() + " ", bodies[0], bodies[1]));
            }, p.getKey());
        }
        List<Place> all = new ArrayList<>(places.values());
        readOwn(entries, all);
        log.info("Hadith search index: {} hadiths of {} books read in {} ms", entries.size(), all.size(),
                (System.nanoTime() - start) / 1_000_000);
        return new Snapshot(sync, own, List.copyOf(entries), List.copyOf(all));
    }

    /**
     * Reads the books that are not sunnah.com's, after its collections.
     *
     * @param entries where their hadiths are put
     * @param places  where their sections are put
     */
    private void readOwn(List<Entry> entries, List<Place> places) {
        Map<Integer, Place> own = new LinkedHashMap<>();
        jdbc.query("select s.pk_id, replace(lower(b.code), '_', '-'), b.title, coalesce(s.number_in_book, 0), s.title, "
                + "(select count(*) from hadith_item i join hadith_chapter c on c.pk_id = i.chapter_id "
                + "where c.section_id = s.pk_id) from hadith_section s join hadith_book b on b.pk_id = s.book_id "
                + "order by b.pk_id, s.position", rs -> {
                    own.put(rs.getInt(1), new Place(rs.getString(2), rs.getString(3), null, new DtoHadithBook(
                            rs.getString(4), rs.getString(5), null, null, null, rs.getInt(6)),
                            List.of(SearchWords.plain(rs.getString(5))), true));
                });
        jdbc.query("select i.pk_id, c.section_id, coalesce(i.number_in_book, ''), i.text from hadith_item i "
                + "join hadith_chapter c on c.pk_id = i.chapter_id join hadith_section s on s.pk_id = c.section_id "
                + "order by s.book_id, s.position, c.position, i.position", rs -> {
                    entries.add(new Entry(rs.getInt(1), own.get(rs.getInt(2)),
                            " " + rs.getString(3).replaceAll("[^0-9]+", " ").strip() + " ", SearchWords.plain(rs.getString(4)), ""));
                });
        places.addAll(own.values());
    }
}
