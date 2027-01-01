package io.github.omarsherifsayed.tajweed.business.book.service.impl;

import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookFootnote;
import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookPassage;
import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBook;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBooks;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookChapter;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookChapterSummary;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookItem;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoNameOfAllah;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSource;
import io.github.omarsherifsayed.tajweed.business.book.service.BookRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the tables of V1_9_0. Nothing of the books is changed: their texts are given as stored; only the sign that says
 * «this is a heading» is taken off and told by {@link DtoBookItem#heading()}.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookRetrievalServiceImpl implements BookRetrievalService {

    /** What a heading's stored text starts with. */
    private static final String HEADING = "§ ";

    /** The columns of a book, with its licence in the register of sources. */
    private static final String BOOKS = "select code, kind, title, author, edition, source_url, pk_id, "
            + "(select licence from content_source s where s.code = book.code) from book";

    /** The books of one kind, or every book when the kind is {@code null}; the kind is given twice. */
    private static final String OF_KIND = "(select pk_id from book where ?::text is null or kind = ?::text) ";

    /** The chapters of the books, each with its numbered items; the items are counted once for all the chapters. */
    private static final String CHAPTERS = "select c.book_id, c.position, c.title, c.part, c.page, coalesce(n.items, 0) "
            + "from book_chapter c left join (select i.chapter_id, count(i.number_in_book) items from book_item i "
            + "join book_chapter o on o.pk_id = i.chapter_id where o.book_id in " + OF_KIND + "group by i.chapter_id) n "
            + "on n.chapter_id = c.pk_id where c.book_id in " + OF_KIND + "order by c.book_id, c.position";

    /** The Names of the books that explain them, each with its chapter. */
    private static final String NAMES = "select a.book_id, a.number, a.name, c.position from book_name_of_allah a "
            + "join book_chapter c on c.pk_id = a.chapter_id where a.book_id in " + OF_KIND + "order by a.book_id, a.number";

    /** The items of one chapter. */
    private static final String OF_CHAPTER = " in (select pk_id from book_item where chapter_id = ?)";

    /** The database. */
    private final JdbcTemplate jdbc;

    /** Joins a text with its footnotes and Quran passages. */
    private final BookTexts texts;

    /**
     * {@inheritDoc}
     *
     * @param kind the kind of the books, or {@code null} for every book
     * @return the books
     */
    @Override
    public DtoBooks getBooks(String kind) {
        Map<Integer, List<DtoBookChapterSummary>> chapters = new HashMap<>();
        jdbc.query(CHAPTERS, rs -> {
            chapters.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(new DtoBookChapterSummary(rs.getInt(2),
                    rs.getString(3), rs.getString(4), rs.getObject(5, Integer.class), rs.getInt(6)));
        }, kind, kind, kind, kind);
        Map<Integer, List<DtoNameOfAllah>> names = new HashMap<>();
        jdbc.query(NAMES, rs -> {
            names.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                    .add(new DtoNameOfAllah(rs.getInt(2), rs.getString(3), rs.getInt(4)));
        }, kind, kind);
        return new DtoBooks(jdbc.query(BOOKS + " where pk_id in " + OF_KIND + "order by pk_id", (rs, n) -> new DtoBook(source(rs),
                chapters.getOrDefault(rs.getInt(7), List.of()), names.getOrDefault(rs.getInt(7), List.of())), kind, kind));
    }

    /**
     * {@inheritDoc}
     *
     * @param code   the book's code
     * @param number the chapter's place in the book
     * @return the chapter
     */
    @Override
    public DtoBookChapter getChapter(String code, int number) {
        List<Chapter> found = jdbc.query("select c.pk_id, c.title, c.page, c.text, (select count(*) from book_chapter a "
                + "where a.book_id = c.book_id), c.part from book_chapter c join book b on b.pk_id = c.book_id "
                + "where b.code = ? and c.position = ?", (rs, n) -> new Chapter(rs.getInt(1), rs.getString(2),
                rs.getObject(3, Integer.class), rs.getString(4), rs.getInt(5), rs.getString(6)), code, number);
        if (found.isEmpty()) {
            throw new BaseException(ErrorCode.NOT_FOUND_BOOK_CHAPTER);
        }
        Chapter c = found.getFirst();
        List<BookFootnote> footnotes = jdbc.query("select pk_id, chapter_id, item_id, page, position, text "
                + "from book_footnote where chapter_id = ? or item_id" + OF_CHAPTER, (rs, n) -> new BookFootnote(
                rs.getInt(1), (Integer) rs.getObject(2), (Integer) rs.getObject(3), rs.getInt(4), rs.getInt(5),
                rs.getString(6)), c.id(), c.id());
        List<BookPassage> passages = jdbc.query("select p.chapter_id, p.item_id, p.occurrence, p.surah_id, s.name_ar, "
                + "p.ayah_from, p.ayah_to, p.word_from, p.word_to from book_quran_passage p "
                + "join surah s on s.pk_id = p.surah_id where p.chapter_id = ? or p.item_id" + OF_CHAPTER,
                (rs, n) -> new BookPassage((Integer) rs.getObject(1), (Integer) rs.getObject(2), rs.getInt(3),
                        rs.getInt(4), rs.getString(5), rs.getInt(6), rs.getInt(7), (Integer) rs.getObject(8),
                        (Integer) rs.getObject(9)), c.id(), c.id());
        List<DtoBookItem> items = jdbc.query("select pk_id, position, number_in_book, page, text, repeat_count, "
                + "repeat_text from book_item where chapter_id = ? order by position", (rs, n) -> {
                    int id = rs.getInt(1);
                    String text = rs.getString(5);
                    boolean heading = text.startsWith(HEADING);
                    return new DtoBookItem(rs.getInt(2), (Integer) rs.getObject(3), heading,
                            rs.getObject(4, Integer.class),
                            texts.text(heading ? text.substring(HEADING.length()) : text,
                                    BookTexts.own(footnotes, null, id), BookTexts.own(passages, null, id), 0),
                            (Integer) rs.getObject(6), rs.getString(7));
                }, c.id());
        DtoBookSource source = jdbc.queryForObject(BOOKS + " where code = ?", (rs, n) -> source(rs), code);
        return new DtoBookChapter(number, c.title(), c.part(), c.page(), c.text() == null ? null : texts.text(c.text(),
                BookTexts.own(footnotes, c.id(), null), BookTexts.own(passages, c.id(), null), 0), items,
                number > 1 ? number - 1 : null, number < c.last() ? number + 1 : null, source);
    }

    /**
     * A book's row as its source.
     *
     * @param rs a row of {@link #BOOKS}
     * @return the source
     * @throws SQLException if a column cannot be read
     */
    private static DtoBookSource source(ResultSet rs) throws SQLException {
        return new DtoBookSource(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getString(6), rs.getString(8));
    }

    /**
     * A chapter's row.
     *
     * @param id    its key
     * @param title its title
     * @param page  its first page, or {@code null}
     * @param text  its own text, or {@code null}
     * @param last  how many chapters its book has
     * @param part  the part it stands in, or {@code null}
     */
    private record Chapter(int id, String title, Integer page, String text, int last, String part) {
    }
}
