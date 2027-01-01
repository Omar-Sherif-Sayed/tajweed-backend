package io.github.omarsherifsayed.tajweed.business.meaning.scheduler;

import io.github.omarsherifsayed.tajweed.business.meaning.search.AyahPhrase;
import io.github.omarsherifsayed.tajweed.business.source.entity.ContentSync;
import io.github.omarsherifsayed.tajweed.business.source.repository.ContentSyncRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Finds the ayah of each entry of «غريب القرآن»: the book's chapter gives the surah and the number, and the phrase the entry
 * explains must be found in that very ayah ({@link AyahPhrase}). An entry without a number, or whose phrase is not there
 * — a wrong number, another reading, another spelling — gets no ayah, and stays in the dictionary alone.
 *
 * <p>Only places are written; the texts of the Quran and of the book are read. The counts must be the reviewed ones, or nothing is
 * kept. Run again after the dictionary is read again, as its entries, and these places with them, are then new.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EntryAyahImport {

    /** The code of this import in {@code content_sync}. */
    public static final String CODE = "ENTRY_AYAHS";

    /** A chapter that names a surah and its ayahs: «سورة البقرة: 24», «سورة النجم: 6، 7», «سورة الصافات: 104-105». */
    private static final Pattern CHAPTER = Pattern.compile("سورة ([^:]*): (.*)");

    /** A number. */
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    /** How many rows are written at a time. */
    private static final int BATCH = 1000;

    /** Reads the book and the ayahs, and writes the places. */
    private final JdbcTemplate jdbc;

    /** Replaces the rows in one transaction. */
    private final TransactionTemplate transaction;

    /** Records the runs. */
    private final ContentSyncRepository contentSyncRepository;

    /** The time. */
    private final Clock clock;

    /**
     * An ayah's words.
     *
     * @param id      the ayah
     * @param basmala how many of its parts are the basmala written before it
     * @param parts   the parts of its text between the spaces
     */
    private record Words(int id, int basmala, List<String> parts) {
    }

    /**
     * An entry with its ayah's number.
     *
     * @param id      the entry
     * @param head    the phrase it explains
     * @param chapter the chapter it is in
     */
    private record Entry(int id, String head, String chapter) {
    }

    /**
     * Runs the import.
     *
     * @param book the book
     * @return how many entries have their ayah
     */
    public synchronized int run(WordMeaningManifest.EntryBook book) {
        ContentSync state = contentSyncRepository.findByCode(CODE).orElseGet(() -> new ContentSync(CODE));
        state.start(clock.instant());
        state = contentSyncRepository.save(state);
        int placed = 0;
        try {
            List<Object[]> rows = new ArrayList<>();
            int found = places(book, rows);
            transaction.executeWithoutResult(status -> {
                jdbc.update("delete from dictionary_entry_ayah");
                jdbc.batchUpdate("insert into dictionary_entry_ayah (entry_id, ayah_id, first_word, last_word) "
                        + "values (?, ?, ?, ?)", rows, BATCH, (ps, row) -> {
                            for (int i = 0; i < row.length; i++) {
                                ps.setInt(i + 1, (Integer) row[i]);
                            }
                        });
            });
            placed = found;
            state.succeed(rows.size(), book.dictionary(), clock.instant());
            log.info("Entry ayahs import finished: {} entries of {} have their ayah", placed, book.dictionary());
        } catch (RuntimeException e) {
            state.fail(0, e.getMessage(), clock.instant());
            log.warn("Entry ayahs import stopped: {}", e.getMessage());
        }
        contentSyncRepository.save(state);
        return placed;
    }

    /**
     * Finds the places.
     *
     * @param book the book
     * @param rows filled with entry, ayah, first and last word; one row for each ayah a phrase touches
     * @return how many entries have one
     */
    private int places(WordMeaningManifest.EntryBook book, List<Object[]> rows) {
        Map<String, Integer> surahs = new HashMap<>(book.surahs());
        jdbc.query("select name_ar, pk_id from surah", rs -> {
            surahs.putIfAbsent(rs.getString(1), rs.getInt(2));
        });
        Map<String, Words> ayahs = new HashMap<>();
        jdbc.query("select surah_id, number_in_surah, pk_id, basmala_word_count, text_uthmani from ayah", rs -> {
            ayahs.put(rs.getInt(1) + ":" + rs.getInt(2),
                    new Words(rs.getInt(3), rs.getInt(4), List.of(rs.getString(5).split(" "))));
        });
        List<Entry> entries = jdbc.query("select e.pk_id, e.head, e.chapter from dictionary_entry e join dictionary d "
                        + "on d.pk_id = e.dictionary_id where d.code = ? order by e.position",
                (rs, n) -> new Entry(rs.getInt(1), rs.getString(2), rs.getString(3)), book.dictionary());
        int numbered = 0;
        int placed = 0;
        for (Entry entry : entries) {
            Matcher chapter = CHAPTER.matcher(entry.chapter());
            if (!chapter.matches()) {
                continue;
            }
            numbered++;
            Integer surah = surahs.get(chapter.group(1).strip());
            check(surah != null, "the surah of «" + entry.chapter() + "»");
            List<Object[]> found = places(entry, ayahsOf(surah, chapter.group(2), ayahs));
            rows.addAll(found);
            placed += found.isEmpty() ? 0 : 1;
        }
        check(numbered == book.numbered(), "the entries with an ayah's number: " + numbered);
        check(placed == book.placed(), "the entries found in their ayah: " + placed);
        return placed;
    }

    /**
     * The ayahs a chapter names.
     *
     * @param surah   the surah
     * @param numbers the numbers as the book writes them; a dash is a range
     * @param ayahs   our ayahs, by «surah:ayah»
     * @return the ayahs; one the surah does not have is left out
     */
    private static List<Words> ayahsOf(int surah, String numbers, Map<String, Words> ayahs) {
        List<Integer> named = NUMBER.matcher(numbers).results().map(m -> Integer.valueOf(m.group())).toList();
        List<Words> found = new ArrayList<>();
        if (numbers.contains("-")) {
            for (int n = named.getFirst(); n <= named.getLast(); n++) {
                found.add(ayahs.get(surah + ":" + n));
            }
        } else {
            named.forEach(n -> found.add(ayahs.get(surah + ":" + n)));
        }
        found.removeIf(Objects::isNull);
        return found;
    }

    /**
     * The places of an entry's phrase in its ayahs, read one after the other.
     *
     * @param entry the entry
     * @param ayahs its ayahs
     * @return a row for each ayah the phrase touches; none when it is not found
     */
    private static List<Object[]> places(Entry entry, List<Words> ayahs) {
        List<String> parts = new ArrayList<>();
        List<int[]> at = new ArrayList<>();
        for (Words ayah : ayahs) {
            for (int i = ayah.basmala(); i < ayah.parts().size(); i++) {
                parts.add(ayah.parts().get(i));
                at.add(new int[] {ayah.id(), i});
            }
        }
        AyahPhrase.Place place = AyahPhrase.find(parts, entry.head());
        List<Object[]> rows = new ArrayList<>();
        if (place == null) {
            return rows;
        }
        for (int i = place.first(); i <= place.last(); i++) {
            int[] word = at.get(i);
            if (rows.isEmpty() || !rows.getLast()[1].equals(word[0])) {
                rows.add(new Object[] {entry.id(), word[0], word[1], word[1]});
            } else {
                rows.getLast()[3] = word[1];
            }
        }
        return rows;
    }

    /**
     * Stops the import when a condition does not hold.
     *
     * @param condition what must be true
     * @param what      what was checked
     */
    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("check failed: " + what);
        }
    }
}
