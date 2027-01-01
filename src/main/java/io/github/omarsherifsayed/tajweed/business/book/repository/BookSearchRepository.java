package io.github.omarsherifsayed.tajweed.business.book.repository;

import io.github.omarsherifsayed.tajweed.business.book.HisnBook;
import java.util.List;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the texts that the search looks in: those of «حصن المسلم» and those of every other book.
 */
@Repository
@RequiredArgsConstructor
public class BookSearchRepository {

    /** The texts, in the books' order, a chapter's own text before its items; headings are no texts: book, kind, row, whether it is a chapter's own, chapter, its title, number, page, text. */
    private static final String TEXTS = "select * from (select '" + HisnBook.CODE + "' as code, '" + HisnBook.KIND
            + "' as kind, 0 as book, i.pk_id, false as own, i.chapter_id as chapter, "
            + "c.title, i.pk_id as number, i.page, i.text, i.pk_id as place from hisn_item i join hisn_chapter c on c.pk_id = i.chapter_id "
            + "union all select b.code, b.kind, b.pk_id, i.pk_id, false, c.position, c.title, i.number_in_book, i.page, i.text, i.position "
            + "from book_item i join book_chapter c on c.pk_id = i.chapter_id join book b on b.pk_id = c.book_id "
            + "where i.text not like '§ %' "
            + "union all select b.code, b.kind, b.pk_id, c.pk_id, true, c.position, c.title, null, c.page, c.text, 0 "
            + "from book_chapter c join book b on b.pk_id = c.book_id where c.text is not null) t order by book, chapter, place";

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * Which books are in the database, and in which state: another answer means that a book was added or corrected.
     *
     * @return the books' codes, each with its checksum
     */
    public String books() {
        return jdbc.queryForObject("select coalesce(string_agg(code || sha256, ' ' order by pk_id), '') from book", String.class);
    }

    /**
     * Every text, in the books' order; each is made ready as it is read, so that the long ones are not held twice.
     *
     * @param ready makes a text ready
     * @param <T>   what is kept of a text
     * @return what is kept of each
     */
    public <T> List<T> texts(Function<Text, T> ready) {
        return jdbc.query(TEXTS, (rs, n) -> ready.apply(new Text(rs.getString("kind"),
                new Hit(rs.getString("code"), rs.getInt("pk_id"), rs.getBoolean("own"), rs.getInt("chapter"),
                        rs.getString("title"), rs.getObject("number", Integer.class), rs.getObject("page", Integer.class)),
                rs.getString("text"))));
    }

    /**
     * The text of a hit.
     *
     * @param hit what was found
     * @return its text as stored
     */
    public String text(Hit hit) {
        String table = HisnBook.CODE.equals(hit.book()) ? "hisn_item" : hit.own() ? "book_chapter" : "book_item";
        return jdbc.queryForObject("select text from " + table + " where pk_id = ?", String.class, hit.id());
    }

    /**
     * A text of a book.
     *
     * @param book    the book's code
     * @param id      its row: an item, or a chapter
     * @param own     whether it is the chapter's own text and not an item's
     * @param chapter its chapter's place in the book
     * @param title   its chapter's title
     * @param number  the book's own number, or {@code null}
     * @param page    its page, or {@code null}
     */
    public record Hit(String book, int id, boolean own, int chapter, String title, Integer number, Integer page) {
    }

    /**
     * A text with whose it is.
     *
     * @param kind its book's kind
     * @param hit  whose it is
     * @param text the text as stored
     */
    public record Text(String kind, Hit hit, String text) {
    }
}
