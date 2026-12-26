package io.github.omarsherifsayed.tajweed.business.hadith.search;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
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
 * sunnah.com's hadiths in memory, tidied for the search ({@link HadithWords}): their Arabic and their English, in the
 * order of the collections and of each book. A search reads them all, which takes a few hundredths of a second; the
 * same search in the database takes four seconds. About 40 MB. Read from the database when the application starts, and
 * again after a sync has finished.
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
     */
    public record Place(String collection, String titleAr, String titleEn, DtoHadithBook book, List<String> names) {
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
     * @param entries the hadiths
     * @param places  the books
     */
    private record Snapshot(String sync, List<Entry> entries, List<Place> places) {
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
        List<String> words = HadithWords.words(query);
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (words.isEmpty()) {
            return new Found(List.of(), 0, counts, List.of());
        }
        Snapshot now = current();
        boolean number = words.size() == 1 && words.getFirst().matches(DIGITS);
        boolean arabic = HadithWords.isArabic(String.join(" ", words));
        String digits = " " + words.getFirst() + " ";
        List<Hit> together = new ArrayList<>();
        List<Hit> others = new ArrayList<>();
        for (Entry e : now.entries()) {
            boolean chosen = collection == null || e.place().collection().equals(collection);
            if (book != null && !(chosen && e.place().book().number().equals(book))) {
                continue;
            }
            int match = number
                    ? e.numbers().contains(digits) ? HadithWords.TOGETHER : HadithWords.NONE
                    : HadithWords.match(arabic ? e.arabic() : e.english(), words);
            if (match == HadithWords.NONE) {
                continue;
            }
            counts.merge(e.place().collection(), 1, Integer::sum);
            if (chosen) {
                (match == HadithWords.TOGETHER ? together : others).add(new Hit(e.id(), e.place()));
            }
        }
        together.addAll(others);
        List<Place> books = book != null || number ? List.of() : now.places().stream()
                .filter(p -> collection == null || p.collection().equals(collection))
                .filter(p -> p.names().stream().anyMatch(n -> HadithWords.match(n, words) != HadithWords.NONE)).toList();
        return new Found(together.stream().skip((long) page * size).limit(size).toList(), together.size(), counts, books);
    }

    /**
     * Reads the database again at the next search.
     */
    public void forget() {
        snapshot = null;
    }

    /**
     * What is searched now: read again when a sync has finished since; not while one is running.
     *
     * @return the hadiths and the books
     */
    private Snapshot current() {
        Snapshot now = snapshot;
        String sync = jdbc.query("select status, last_finished_at from content_sync where code = 'SUNNAH_COM'",
                rs -> rs.next() ? rs.getString(1) + " " + rs.getString(2) : "");
        if (now != null && (Objects.equals(now.sync(), sync) || sync.startsWith("RUNNING"))) {
            return now;
        }
        synchronized (this) {
            if (snapshot == null || snapshot == now) {
                snapshot = read(sync);
            }
            return snapshot;
        }
    }

    /**
     * Reads the hadiths and tidies them.
     *
     * @param sync the last sync
     * @return the reading
     */
    private Snapshot read(String sync) {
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
                                        .map(HadithWords::plain).toList()));
                    }
                });
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<Integer, Place> p : places.entrySet()) {
            Map<Integer, String[]> texts = new HashMap<>();
            jdbc.query("select t.hadith_id, t.language, t.body from sunnah_hadith_text t "
                    + "join sunnah_hadith h on h.pk_id = t.hadith_id where h.book_id = ? and t.language in ('ar', 'en')",
                    rs -> {
                        texts.computeIfAbsent(rs.getInt(1), k -> new String[] {"", ""})["ar".equals(rs.getString(2)) ? 0 : 1]
                                = HadithWords.plain(rs.getString(3));
                    }, p.getKey());
            jdbc.query("select pk_id, hadith_number from sunnah_hadith where book_id = ? order by position", rs -> {
                String[] own = texts.getOrDefault(rs.getInt(1), new String[] {"", ""});
                entries.add(new Entry(rs.getInt(1), p.getValue(),
                        " " + rs.getString(2).replaceAll("[^0-9]+", " ").strip() + " ", own[0], own[1]));
            }, p.getKey());
        }
        log.info("Hadith search index: {} hadiths of {} books read in {} ms", entries.size(), places.size(),
                (System.nanoTime() - start) / 1_000_000);
        return new Snapshot(sync, List.copyOf(entries), List.copyOf(places.values()));
    }
}
