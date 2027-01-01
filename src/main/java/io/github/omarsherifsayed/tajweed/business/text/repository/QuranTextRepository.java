package io.github.omarsherifsayed.tajweed.business.text.repository;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the Quran's text for the passages of a book and of a subject: as stored, never changed.
 */
@Repository
@RequiredArgsConstructor
public class QuranTextRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * Some ayahs of a surah.
     *
     * @param surah the surah
     * @param from  the first ayah
     * @param to    the last ayah
     * @return the ayahs there are, in order
     */
    public List<AyahText> ayahs(int surah, int from, int to) {
        return jdbc.query("select number_in_surah, text_uthmani, basmala_word_count from ayah where surah_id = ? "
                + "and number_in_surah between ? and ? order by number_in_surah",
                (rs, n) -> new AyahText(rs.getInt(1), rs.getString(2), rs.getInt(3)), surah, from, to);
    }

    /**
     * A surah's Arabic name.
     *
     * @param surah the surah
     * @return its name
     */
    public String surahName(int surah) {
        return jdbc.queryForObject("select name_ar from surah where pk_id = ?", String.class, surah);
    }

    /**
     * The search text of every ayah, without tashkeel.
     *
     * @return the texts, in the mushaf's order
     */
    public List<String> cleanTexts() {
        return jdbc.queryForList("select text_simple_clean from ayah_search_text order by ayah_id", String.class);
    }

    /**
     * An ayah's text.
     *
     * @param number       its number in its surah
     * @param text         its text as stored
     * @param basmalaWords the words of the basmala it begins with
     */
    public record AyahText(int number, String text, int basmalaWords) {
    }
}
