package db.migration;

/**
 * Brings the ruqyah (F38) of a database that imported it before the review of the evening of 2026-12-26 to the
 * corrected file: five slips of a vowel mark, found by comparing every word of the book, and every pair of words, with
 * the hadith, tafsir and dictionary texts. Every correction is written, with its reason, inside its file.
 *
 * <p>The work is that of {@link V1_14_2__CorrectDuas}, run once more: only texts that differ from the files are written.
 */
public class V1_14_3__CorrectRuqyah extends V1_14_2__CorrectDuas {

    /**
     * Created by Flyway.
     */
    public V1_14_3__CorrectRuqyah() {
        // no state
    }
}
