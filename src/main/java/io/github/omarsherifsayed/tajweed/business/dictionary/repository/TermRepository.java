package io.github.omarsherifsayed.tajweed.business.dictionary.repository;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads what the encyclopedia of terms is made of: the titles of the entries of its books, and the entries of one term.
 */
@Repository
@RequiredArgsConstructor
public class TermRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The title of an entry.
     *
     * @param dictionary its book's code
     * @param number     its number
     * @param head       its title, as the book has it
     */
    public record Title(String dictionary, int number, String head) {
    }

    /**
     * One entry with its place.
     *
     * @param dictionary its book's code
     * @param number     its number
     * @param head       its title
     * @param volume     the volume
     * @param page       the page, or {@code null}
     * @param chapter    the chapter
     * @param text       its text
     */
    public record Entry(String dictionary, int number, String head, int volume, Integer page, String chapter, String text) {
    }

    /**
     * When the books were last read, which changes when they are read again.
     *
     * @param code the import's code in {@code content_sync}
     * @return the time, or an empty text before the first time
     */
    public String readAt(String code) {
        return jdbc.queryForList("select coalesce(last_success_at::text, '') from content_sync where code = ?", String.class, code)
                .stream().findFirst().orElse("");
    }

    /**
     * The titles of the entries of some books, without the chapters' introductions.
     *
     * @param dictionaries the books' codes
     * @return the titles, the books by the year their author died, each in its order
     */
    public List<Title> titles(List<String> dictionaries) {
        return jdbc.query("select d.code, e.source_number, e.head from dictionary_entry e join dictionary d on d.pk_id = e.dictionary_id "
                        + "where d.code = any(string_to_array(?, ',')) and not e.is_section order by d.death_year_hijri, d.position, e.position",
                (rs, n) -> new Title(rs.getString(1), rs.getInt(2), rs.getString(3)), String.join(",", dictionaries));
    }

    /**
     * Some entries of one book.
     *
     * @param dictionary the book's code
     * @param numbers    their numbers
     * @return the entries, in the book's order
     */
    public List<Entry> entries(String dictionary, List<Integer> numbers) {
        return jdbc.query("select e.source_number, e.head, e.volume, e.page, e.chapter, e.text from dictionary_entry e "
                        + "join dictionary d on d.pk_id = e.dictionary_id where d.code = ? and e.source_number = any(?) order by e.position",
                (rs, n) -> new Entry(dictionary, rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getObject(4, Integer.class), rs.getString(5),
                        rs.getString(6)), dictionary, numbers.toArray(new Integer[0]));
    }
}
