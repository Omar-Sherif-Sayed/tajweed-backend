package io.github.omarsherifsayed.tajweed.business.book.repository;

import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookChapterSummary;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSearchCount;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSource;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoNameOfAllah;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Reads the tables of V1_9_0: the books, their chapters, their items and the Names of Allah they explain.
 */
@Repository
@RequiredArgsConstructor
public class BookRepository {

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

    /** A book's row as its source. */
    private static final RowMapper<DtoBookSource> SOURCE = (rs, n) -> new DtoBookSource(rs.getString(1), rs.getString(2),
            rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(8));

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The books of one kind or of every kind.
     *
     * @param kind the kind, or {@code null} for every book
     * @return the book's key → the book, in order
     */
    public SequencedMap<Integer, DtoBookSource> books(String kind) {
        SequencedMap<Integer, DtoBookSource> books = new LinkedHashMap<>();
        jdbc.query(BOOKS + " where pk_id in " + OF_KIND + "order by pk_id", rs -> {
            books.put(rs.getInt(7), SOURCE.mapRow(rs, 0));
        }, kind, kind);
        return books;
    }

    /**
     * One book.
     *
     * @param code its code
     * @return the book
     */
    public DtoBookSource book(String code) {
        return jdbc.queryForObject(BOOKS + " where code = ?", SOURCE, code);
    }

    /**
     * Whether a book is there in one state.
     *
     * @param code   its code
     * @param sha256 the checksum of its file
     * @return {@code true} when it was read from that file
     */
    public boolean holds(String code, String sha256) {
        return Boolean.TRUE.equals(jdbc.queryForObject("select exists (select 1 from book where code = ? and sha256 = ?)", Boolean.class,
                code, sha256));
    }

    /**
     * The chapters of the books of one kind or of every kind.
     *
     * @param kind the kind, or {@code null} for every book
     * @return the book's key → its chapters, in order
     */
    public Map<Integer, List<DtoBookChapterSummary>> chapters(String kind) {
        Map<Integer, List<DtoBookChapterSummary>> chapters = new HashMap<>();
        jdbc.query(CHAPTERS, rs -> {
            chapters.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(new DtoBookChapterSummary(rs.getInt(2),
                    rs.getString(3), rs.getString(4), rs.getObject(5, Integer.class), rs.getInt(6)));
        }, kind, kind, kind, kind);
        return chapters;
    }

    /**
     * The Names of Allah that the books of one kind or of every kind explain.
     *
     * @param kind the kind, or {@code null} for every book
     * @return the book's key → its Names, in order
     */
    public Map<Integer, List<DtoNameOfAllah>> names(String kind) {
        Map<Integer, List<DtoNameOfAllah>> names = new HashMap<>();
        jdbc.query(NAMES, rs -> {
            names.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                    .add(new DtoNameOfAllah(rs.getInt(2), rs.getString(3), rs.getInt(4)));
        }, kind, kind);
        return names;
    }

    /**
     * One chapter.
     *
     * @param code   its book's code
     * @param number its place in the book
     * @return the chapter, or nothing
     */
    public Optional<Chapter> chapter(String code, int number) {
        return jdbc.query("select c.pk_id, c.title, c.page, c.text, (select count(*) from book_chapter a "
                + "where a.book_id = c.book_id), c.part from book_chapter c join book b on b.pk_id = c.book_id "
                + "where b.code = ? and c.position = ?", (rs, n) -> new Chapter(rs.getInt(1), rs.getString(2),
                rs.getObject(3, Integer.class), rs.getString(4), rs.getInt(5), rs.getString(6)), code, number)
                .stream().findFirst();
    }

    /**
     * The items of a chapter.
     *
     * @param chapter the chapter's key
     * @return its items, in order
     */
    public List<Item> items(int chapter) {
        return jdbc.query("select pk_id, position, number_in_book, page, text, repeat_count, repeat_text from book_item "
                + "where chapter_id = ? order by position", (rs, n) -> new Item(rs.getInt(1), rs.getInt(2),
                rs.getObject(3, Integer.class), rs.getObject(4, Integer.class), rs.getString(5),
                rs.getObject(6, Integer.class), rs.getString(7)), chapter);
    }

    /**
     * A book that holds what was searched.
     *
     * @param code  its code
     * @param count how many of its texts were found
     * @return the book with its count
     */
    public DtoBookSearchCount searchCount(String code, int count) {
        return jdbc.queryForObject("select title, author from book where code = ?",
                (rs, n) -> new DtoBookSearchCount(code, rs.getString(1), rs.getString(2), count), code);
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
    public record Chapter(int id, String title, Integer page, String text, int last, String part) {
    }

    /**
     * An item's row.
     *
     * @param id          its key
     * @param position    its place in the chapter
     * @param number      the book's own number, or {@code null}
     * @param page        its page, or {@code null}
     * @param text        its text as stored
     * @param repeatCount how many times it is said, or {@code null}
     * @param repeatText  the book's words of that count, or {@code null}
     */
    public record Item(int id, int position, Integer number, Integer page, String text, Integer repeatCount, String repeatText) {
    }
}
