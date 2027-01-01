package io.github.omarsherifsayed.tajweed.business.meaning.repository;

import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads what the books say of an ayah's words: QuranEnc's text, and the entries of a book of rare words.
 */
@Repository
@RequiredArgsConstructor
public class AyahMeaningRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * QuranEnc's text for an ayah.
     *
     * @param ayah the ayah's key
     * @param sync the code of its sync
     * @return the text with the checksum of the version it is of, or nothing
     */
    public Optional<Received> received(int ayah, String sync) {
        return jdbc.query("select m.text, s.sync_token from ayah_word_meaning m left join content_sync s on s.code = ? "
                + "where m.ayah_id = ?", (rs, n) -> new Received(rs.getString(1), rs.getString(2)), sync, ayah).stream().findFirst();
    }

    /**
     * The entries of the dictionary that explain a word of an ayah.
     *
     * @param ayah the ayah's key
     * @return the entries, in the book's order
     */
    public List<Entry> entries(int ayah) {
        return jdbc.query("select d.title, d.author, e.head, e.text, e.source_number from dictionary_entry_ayah a "
                + "join dictionary_entry e on e.pk_id = a.entry_id join dictionary d on d.pk_id = e.dictionary_id "
                + "where a.ayah_id = ? order by e.position", (rs, n) -> new Entry(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getInt(5)), ayah);
    }

    /**
     * A text as received.
     *
     * @param text    the text
     * @param version the checksum of its version, or {@code null}
     */
    public record Received(String text, String version) {
    }

    /**
     * An entry.
     *
     * @param title  its book's title
     * @param author its book's author
     * @param head   its title: the word explained
     * @param text   its text
     * @param number its number
     */
    public record Entry(String title, String author, String head, String text, int number) {
    }
}
