package io.github.omarsherifsayed.tajweed.business.text.repository;

import io.github.omarsherifsayed.tajweed.business.text.BookFootnote;
import io.github.omarsherifsayed.tajweed.business.text.BookPassage;
import io.github.omarsherifsayed.tajweed.business.text.BookTables;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads what stands under the texts of a book: the footnotes and the Quran passages of a chapter's own text and of its items.
 */
@Repository
@RequiredArgsConstructor
public class BookPartRepository {

    /** The rows of one chapter: those of its own text and those of its items. */
    private static final String OF_CHAPTER = " where r.chapter_id = ? or r.item_id in (select pk_id from %sitem where chapter_id = ?)";

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * Every footnote of the tables.
     *
     * @param tables the tables
     * @return the footnotes
     */
    public List<BookFootnote> footnotes(BookTables tables) {
        return footnotes(tables, "");
    }

    /**
     * The footnotes of a chapter, its items' among them.
     *
     * @param tables  the tables
     * @param chapter the chapter's key
     * @return the footnotes
     */
    public List<BookFootnote> footnotesOfChapter(BookTables tables, int chapter) {
        return footnotes(tables, OF_CHAPTER.formatted(tables.prefix()), chapter, chapter);
    }

    /**
     * The footnotes of one text.
     *
     * @param tables the tables
     * @param own    whether the text is a chapter's own, and not an item's
     * @param id     the key of the chapter or of the item
     * @return the footnotes
     */
    public List<BookFootnote> footnotesOfText(BookTables tables, boolean own, int id) {
        return footnotes(tables, ofText(own), id);
    }

    /**
     * Every Quran passage of the tables.
     *
     * @param tables the tables
     * @return the passages
     */
    public List<BookPassage> passages(BookTables tables) {
        return passages(tables, "");
    }

    /**
     * The Quran passages of a chapter, its items' among them.
     *
     * @param tables  the tables
     * @param chapter the chapter's key
     * @return the passages
     */
    public List<BookPassage> passagesOfChapter(BookTables tables, int chapter) {
        return passages(tables, OF_CHAPTER.formatted(tables.prefix()), chapter, chapter);
    }

    /**
     * The Quran passages of one text.
     *
     * @param tables the tables
     * @param own    whether the text is a chapter's own, and not an item's
     * @param id     the key of the chapter or of the item
     * @return the passages
     */
    public List<BookPassage> passagesOfText(BookTables tables, boolean own, int id) {
        return passages(tables, ofText(own), id);
    }

    /**
     * The condition on the rows of one text.
     *
     * @param own whether the text is a chapter's own
     * @return the condition, with one argument
     */
    private static String ofText(boolean own) {
        return own ? " where r.chapter_id = ?" : " where r.item_id = ?";
    }

    /**
     * Reads footnotes.
     *
     * @param tables the tables
     * @param where  the condition on a row {@code r}
     * @param args   its arguments
     * @return the footnotes
     */
    private List<BookFootnote> footnotes(BookTables tables, String where, Object... args) {
        return jdbc.query("select r.pk_id, r.chapter_id, r.item_id, r.page, r." + tables.marker() + ", r.text from "
                + tables.prefix() + "footnote r" + where, (rs, n) -> new BookFootnote(rs.getInt(1),
                rs.getObject(2, Integer.class), rs.getObject(3, Integer.class), rs.getInt(4), rs.getInt(5), rs.getString(6)), args);
    }

    /**
     * Reads passages, each with its surah's name.
     *
     * @param tables the tables
     * @param where  the condition on a row {@code r}
     * @param args   its arguments
     * @return the passages
     */
    private List<BookPassage> passages(BookTables tables, String where, Object... args) {
        return jdbc.query("select r.chapter_id, r.item_id, r.occurrence, r.surah_id, s.name_ar, r.ayah_from, r.ayah_to, "
                + "r.word_from, r.word_to from " + tables.prefix() + "quran_passage r join surah s on s.pk_id = r.surah_id" + where,
                (rs, n) -> new BookPassage(rs.getObject(1, Integer.class), rs.getObject(2, Integer.class), rs.getInt(3),
                        rs.getInt(4), rs.getString(5), rs.getInt(6), rs.getInt(7), rs.getObject(8, Integer.class),
                        rs.getObject(9, Integer.class)), args);
    }
}
