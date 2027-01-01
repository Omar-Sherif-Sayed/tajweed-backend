package io.github.omarsherifsayed.tajweed.business.hadith.repository;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapterText;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollection;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithGrade;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Reads the tables of sunnah.com's collections ({@code sunnah_*}): the collections, their books, chapters and hadiths, as the sync stored them.
 */
@Repository
@RequiredArgsConstructor
public class SunnahRepository {

    /** The collections with their titles and the hadiths stored. */
    private static final String COLLECTIONS = "select c.pk_id, c.name, c.has_chapters, c.total_hadith, "
            + "(select title from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'ar') title_ar, "
            + "(select title from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'en') title_en, "
            + "(select short_intro from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'en') "
            + "intro_en, (select count(*) from sunnah_hadith h where h.collection_id = c.pk_id) hadiths "
            + "from sunnah_collection c";

    /** A book with its names and the hadiths stored. */
    private static final String BOOK_COLUMNS = "select b.pk_id, b.book_number, b.hadith_start_number, b.hadith_end_number, "
            + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'ar') name_ar, "
            + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'en') name_en, "
            + "(select count(*) from sunnah_hadith h where h.book_id = b.pk_id) hadiths from sunnah_book b ";

    /** The books of a collection. */
    private static final String BOOKS = BOOK_COLUMNS + "where b.collection_id = ?";

    /** One book. */
    private static final String BOOK = BOOK_COLUMNS + "where b.pk_id = ?";

    /** A collection's row with its key. */
    private static final RowMapper<Keyed<DtoHadithCollection>> COLLECTION = (rs, n) -> new Keyed<>(rs.getInt("pk_id"),
            new DtoHadithCollection(rs.getString("name"), rs.getString("title_ar"), rs.getString("title_en"), rs.getString("intro_en"),
                    rs.getBoolean("has_chapters"), rs.getInt("hadiths"), rs.getObject("total_hadith", Integer.class), null));

    /** A book's row with its key. */
    private static final RowMapper<Keyed<DtoHadithBook>> BOOK_ROW = (rs, n) -> new Keyed<>(rs.getInt("pk_id"),
            new DtoHadithBook(rs.getString("book_number"), rs.getString("name_ar"), rs.getString("name_en"),
                    rs.getObject("hadith_start_number", Integer.class), rs.getObject("hadith_end_number", Integer.class),
                    rs.getInt("hadiths")));

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * Every collection, those without a hadith too.
     *
     * @return the collections, in sunnah.com's order
     */
    public List<Keyed<DtoHadithCollection>> collections() {
        return jdbc.query(COLLECTIONS + " order by c.position", COLLECTION);
    }

    /**
     * One collection.
     *
     * @param name its name
     * @return it, or nothing
     */
    public Optional<Keyed<DtoHadithCollection>> collection(String name) {
        return jdbc.query(COLLECTIONS + " where c.name = ?", COLLECTION, name).stream().findFirst();
    }

    /**
     * The books of a collection, those without a hadith too.
     *
     * @param collection the collection's key
     * @return its books, in order
     */
    public List<Keyed<DtoHadithBook>> books(int collection) {
        return jdbc.query(BOOKS + " order by b.position", BOOK_ROW, collection);
    }

    /**
     * A book of a collection.
     *
     * @param collection the collection's key
     * @param number     the book's number
     * @return it, or nothing
     */
    public Optional<Keyed<DtoHadithBook>> book(int collection, String number) {
        return jdbc.query(BOOKS + " and b.book_number = ?", BOOK_ROW, collection, number).stream().findFirst();
    }

    /**
     * A book.
     *
     * @param id its key
     * @return the book
     */
    public DtoHadithBook book(int id) {
        return jdbc.queryForObject(BOOK, BOOK_ROW, id).value();
    }

    /**
     * One page of a book's hadiths.
     *
     * @param book the book's key
     * @param page the page, from 0
     * @param size the page's size
     * @return their rows, in order
     */
    public List<Integer> hadithsOfBook(int book, int page, int size) {
        return jdbc.queryForList("select pk_id from sunnah_hadith where book_id = ? order by position limit ? offset ?",
                Integer.class, book, size, (long) page * size);
    }

    /**
     * The hadiths of a chapter.
     *
     * @param chapter the chapter's key
     * @return their rows, in order
     */
    public List<Integer> hadithsOfChapter(int chapter) {
        return jdbc.queryForList("select pk_id from sunnah_hadith where chapter_id = ? order by position", Integer.class, chapter);
    }

    /**
     * Where a chapter stands.
     *
     * @param chapter the chapter's key
     * @return its book and its collection, or nothing
     */
    public Optional<PlaceOf> placeOfChapter(int chapter) {
        return place("select b.pk_id, c.name from sunnah_chapter ch join sunnah_book b on b.pk_id = ch.book_id "
                + "join sunnah_collection c on c.pk_id = b.collection_id where ch.pk_id = ?", chapter);
    }

    /**
     * Where a hadith stands.
     *
     * @param hadith its row
     * @return its book and its collection, or nothing
     */
    public Optional<PlaceOf> placeOfHadith(int hadith) {
        return place("select h.book_id, c.name from sunnah_hadith h join sunnah_collection c on c.pk_id = h.collection_id "
                + "where h.pk_id = ?", hadith);
    }

    /**
     * The titles of a chapter.
     *
     * @param chapter the chapter's key
     * @return one for each language, Arabic first
     */
    public List<DtoHadithChapterText> chapterTexts(int chapter) {
        return jdbc.query("select language, chapter_number, chapter_title, intro "
                + "from sunnah_chapter_text where chapter_id = ? order by case language when 'ar' then 0 else 1 end, language",
                (rs, n) -> new DtoHadithChapterText(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)), chapter);
    }

    /**
     * Some hadiths, without their texts.
     *
     * @param ids their rows, one at least
     * @return the hadiths
     */
    public List<Hadith> hadiths(List<Integer> ids) {
        return jdbc.query("select h.pk_id, h.hadith_number, ch.chapter_key, c.name from sunnah_hadith h "
                + "join sunnah_collection c on c.pk_id = h.collection_id "
                + "left join sunnah_chapter ch on ch.pk_id = h.chapter_id where h.pk_id in (" + in(ids) + ")",
                (rs, n) -> new Hadith(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4)));
    }

    /**
     * The grades of some hadiths.
     *
     * @param ids their rows, one at least
     * @return a text's key → its grades, in order
     */
    public Map<Integer, List<DtoHadithGrade>> grades(List<Integer> ids) {
        Map<Integer, List<DtoHadithGrade>> grades = new LinkedHashMap<>();
        jdbc.query("select g.hadith_text_id, g.graded_by, g.grade from sunnah_hadith_grade g "
                + "join sunnah_hadith_text t on t.pk_id = g.hadith_text_id where t.hadith_id in (" + in(ids) + ") "
                + "order by g.hadith_text_id, g.position", rs -> {
                    grades.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(new DtoHadithGrade(rs.getString(2), rs.getString(3)));
                });
        return grades;
    }

    /**
     * The texts of some hadiths.
     *
     * @param ids their rows, one at least
     * @return the texts, the Arabic of each hadith first, then the English
     */
    public List<Text> texts(List<Integer> ids) {
        return jdbc.query("select t.hadith_id, t.pk_id, t.language, t.chapter_number, t.chapter_title, t.body, t.urn "
                + "from sunnah_hadith_text t where t.hadith_id in (" + in(ids) + ") "
                + "order by t.hadith_id, case t.language when 'ar' then 0 when 'en' then 1 else 2 end, t.language",
                (rs, n) -> new Text(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getString(6), rs.getObject(7) == null ? null : rs.getInt(7)));
    }

    /**
     * Where something stands.
     *
     * @param sql the question: a book's key and a collection's name
     * @param id  its argument
     * @return the place, or nothing
     */
    private Optional<PlaceOf> place(String sql, int id) {
        return jdbc.query(sql, (rs, n) -> new PlaceOf(rs.getInt(1), rs.getString(2)), id).stream().findFirst();
    }

    /**
     * Numbers as a list of a question.
     *
     * @param ids the numbers
     * @return them with commas between them
     */
    private static String in(List<Integer> ids) {
        return String.join(",", ids.stream().map(String::valueOf).toList());
    }

    /**
     * A book and its collection.
     *
     * @param book       the book's key
     * @param collection the collection's name
     */
    public record PlaceOf(int book, String collection) {
    }

    /**
     * A hadith's row.
     *
     * @param id         its key
     * @param number     its number
     * @param chapter    its chapter's key at sunnah.com, or {@code null}
     * @param collection its collection's name
     */
    public record Hadith(int id, String number, String chapter, String collection) {
    }

    /**
     * A text's row.
     *
     * @param hadith        its hadith's row
     * @param id            its key
     * @param language      its language
     * @param chapterNumber its chapter's number, or {@code null}
     * @param chapterTitle  its chapter's title, or {@code null}
     * @param body          the text as received
     * @param urn           its number at sunnah.com, or {@code null}
     */
    public record Text(int hadith, int id, String language, String chapterNumber, String chapterTitle, String body, Integer urn) {
    }
}
