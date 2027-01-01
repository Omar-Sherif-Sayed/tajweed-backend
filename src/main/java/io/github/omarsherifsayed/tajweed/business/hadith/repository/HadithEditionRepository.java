package io.github.omarsherifsayed.tajweed.business.hadith.repository;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollection;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithEdition;
import io.github.omarsherifsayed.tajweed.business.text.BookPassage;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the books of hadith that are not sunnah.com's ({@code hadith_*}): Malik's Muwatta and al-Darimi, each from one printed edition.
 */
@Repository
@RequiredArgsConstructor
public class HadithEditionRepository {

    /** A book's name in the paths: its code in small letters ({@code muwatta-yahya}). */
    private static final String NAME = "replace(lower(b.code), '_', '-')";

    /** The books with their texts counted. */
    private static final String COLLECTIONS = "select b.pk_id, " + NAME + ", b.title, b.author, b.narrator, b.edition, "
            + "b.source_url, (select licence from content_source s where s.code = b.code), "
            + "(select count(*) from hadith_item i join hadith_chapter c on c.pk_id = i.chapter_id "
            + "join hadith_section s on s.pk_id = c.section_id where s.book_id = b.pk_id) from hadith_book b";

    /** The sections with their texts counted. */
    private static final String SECTIONS = "select s.pk_id, coalesce(s.number_in_book, 0), s.title, "
            + "(select count(*) from hadith_item i join hadith_chapter c on c.pk_id = i.chapter_id "
            + "where c.section_id = s.pk_id) from hadith_section s where s.book_id = ?";

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The books, in their order.
     *
     * @return the books
     */
    public List<Keyed<DtoHadithCollection>> collections() {
        return jdbc.query(COLLECTIONS + " order by b.pk_id", (rs, n) -> new Keyed<>(rs.getInt(1),
                new DtoHadithCollection(rs.getString(2), rs.getString(3), null, null, true, rs.getInt(9), null,
                        new DtoHadithEdition(rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7),
                                rs.getString(8)))));
    }

    /**
     * The sections of a book, in its order; the introduction's number is 0.
     *
     * @param book the book's key
     * @return the sections
     */
    public List<Keyed<DtoHadithBook>> sections(int book) {
        return jdbc.query(SECTIONS + " order by s.position", (rs, n) -> new Keyed<>(rs.getInt(1), new DtoHadithBook(
                rs.getString(2), rs.getString(3), null, null, null, rs.getInt(4))), book);
    }

    /**
     * One page of a section's texts.
     *
     * @param section the section's key
     * @param page    the page, from 0
     * @param size    the page's size
     * @return their keys, in the book's order
     */
    public List<Integer> items(int section, int page, int size) {
        return jdbc.queryForList("select i.pk_id from hadith_item i join hadith_chapter c on c.pk_id = i.chapter_id "
                + "where c.section_id = ? order by c.position, i.position limit ? offset ?", Integer.class, section, size,
                (long) page * size);
    }

    /**
     * The texts of a chapter.
     *
     * @param chapter the chapter's key
     * @return their keys, in order
     */
    public List<Integer> itemsOfChapter(int chapter) {
        return jdbc.queryForList("select pk_id from hadith_item where chapter_id = ? order by position", Integer.class, chapter);
    }

    /**
     * A chapter.
     *
     * @param id its key
     * @return it, or nothing
     */
    public Optional<Chapter> chapter(int id) {
        return jdbc.query("select s.book_id, s.pk_id, c.title from hadith_chapter c "
                + "join hadith_section s on s.pk_id = c.section_id where c.pk_id = ?",
                (rs, n) -> new Chapter(rs.getInt(1), rs.getInt(2), rs.getString(3)), id).stream().findFirst();
    }

    /**
     * The Quran passages of some texts.
     *
     * @param ids the texts' keys, one at least
     * @return the passages
     */
    public List<BookPassage> passages(List<Integer> ids) {
        return jdbc.query("select p.item_id, p.occurrence, p.surah_id, s.name_ar, p.ayah_from, "
                + "p.ayah_to, p.word_from, p.word_to from hadith_quran_passage p join surah s on s.pk_id = p.surah_id "
                + "where p.item_id in (" + in(ids) + ")", (rs, n) -> new BookPassage(null, rs.getInt(1), rs.getInt(2),
                rs.getInt(3), rs.getString(4), rs.getInt(5), rs.getInt(6), rs.getObject(7, Integer.class),
                rs.getObject(8, Integer.class)));
    }

    /**
     * Some texts, each with its chapter and its book's address.
     *
     * @param ids their keys, one at least
     * @return the texts
     */
    public List<Item> texts(List<Integer> ids) {
        return jdbc.query("select i.pk_id, i.number_in_book, i.text, i.page, c.title, c.pk_id, b.source_url from hadith_item i "
                + "join hadith_chapter c on c.pk_id = i.chapter_id join hadith_section s on s.pk_id = c.section_id "
                + "join hadith_book b on b.pk_id = s.book_id where i.pk_id in (" + in(ids) + ")", (rs, n) -> new Item(rs.getInt(1),
                rs.getString(2), rs.getString(3), rs.getObject(4, Integer.class), rs.getString(5), rs.getString(6), rs.getString(7)));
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
     * A chapter's row.
     *
     * @param book    its book's key
     * @param section its section's key
     * @param title   its title
     */
    public record Chapter(int book, int section, String title) {
    }

    /**
     * A text's row.
     *
     * @param id           its key
     * @param number       its number in the book, or {@code null}
     * @param text         the text as stored
     * @param page         its page, or {@code null}
     * @param chapterTitle its chapter's title
     * @param chapter      its chapter's key
     * @param sourceUrl    its book's address
     */
    public record Item(int id, String number, String text, Integer page, String chapterTitle, String chapter, String sourceUrl) {
    }
}
