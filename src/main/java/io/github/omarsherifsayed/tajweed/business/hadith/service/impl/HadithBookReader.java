package io.github.omarsherifsayed.tajweed.business.hadith.service.impl;

import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookPassage;
import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadith;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithText;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapterText;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollection;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithEdition;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithPlace;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Reads the books of hadith that are not sunnah.com's (the tables of V1_10_0) in the shape of the collections, so that they are
 * browsed and searched beside them. Nothing of the books is changed.
 */
@Component
@RequiredArgsConstructor
class HadithBookReader {

    /** Whose text it is. */
    static final DtoCredit OPENITI = new DtoCredit("OpenITI", "https://doi.org/10.5281/zenodo.17767721",
            "OpenITI corpus 2025.1.9, CC BY-NC-SA 4.0");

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

    /** Joins a text with its Quran passages. */
    private final BookTexts texts;

    /**
     * A row with its key.
     *
     * @param id    the key
     * @param value the row's response object
     * @param <T>   its type
     */
    record Row<T>(int id, T value) {
    }

    /**
     * The books, in their order.
     *
     * @return the books
     */
    List<Row<DtoHadithCollection>> collections() {
        return jdbc.query(COLLECTIONS + " order by b.pk_id", (rs, n) -> new Row<>(rs.getInt(1),
                new DtoHadithCollection(rs.getString(2), rs.getString(3), null, null, true, rs.getInt(9), null,
                        new DtoHadithEdition(rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7),
                                rs.getString(8)))));
    }

    /**
     * A book.
     *
     * @param name its name in the paths
     * @return it, or empty when there is none
     */
    Optional<Row<DtoHadithCollection>> find(String name) {
        return collections().stream().filter(c -> c.value().name().equals(name)).findFirst();
    }

    /**
     * The sections of a book, in its order; the introduction's number is 0.
     *
     * @param book the book's key
     * @return the sections
     */
    List<Row<DtoHadithBook>> sections(int book) {
        return jdbc.query(SECTIONS + " order by s.position", (rs, n) -> new Row<>(rs.getInt(1), new DtoHadithBook(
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
    List<Integer> items(int section, int page, int size) {
        return jdbc.queryForList("select i.pk_id from hadith_item i join hadith_chapter c on c.pk_id = i.chapter_id "
                + "where c.section_id = ? order by c.position, i.position limit ? offset ?", Integer.class, section, size,
                (long) page * size);
    }

    /**
     * A chapter whole.
     *
     * @param id its key
     * @return the chapter, or empty when there is none
     */
    Optional<DtoHadithChapter> chapter(int id) {
        List<Integer> items = jdbc.queryForList("select pk_id from hadith_item where chapter_id = ? order by position",
                Integer.class, id);
        Map<Integer, DtoCollectionHadith> whole = hadiths(items);
        return jdbc.query("select s.book_id, s.pk_id, c.title from hadith_chapter c "
                + "join hadith_section s on s.pk_id = c.section_id where c.pk_id = ?", (rs, n) -> {
                    int book = rs.getInt(1);
                    int section = rs.getInt(2);
                    DtoHadithCollection c = collections().stream().filter(b -> b.id() == book).findFirst().orElseThrow().value();
                    DtoHadithBook s = sections(book).stream().filter(b -> b.id() == section).findFirst().orElseThrow().value();
                    return new DtoHadithChapter(new DtoHadithPlace(c.name(), c.titleAr(), c.titleEn(), s),
                            List.of(new DtoHadithChapterText("ar", null, rs.getString(3), null)),
                            items.stream().map(whole::get).toList());
                }, id).stream().findFirst();
    }

    /**
     * Some texts, whole, each with its chapter's title and its Quran passages from the Tanzil text.
     *
     * @param ids their keys
     * @return key → text
     */
    Map<Integer, DtoCollectionHadith> hadiths(List<Integer> ids) {
        Map<Integer, DtoCollectionHadith> whole = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            return whole;
        }
        String in = String.join(",", ids.stream().map(String::valueOf).toList());
        List<BookPassage> passages = jdbc.query("select p.item_id, p.occurrence, p.surah_id, s.name_ar, p.ayah_from, "
                + "p.ayah_to, p.word_from, p.word_to from hadith_quran_passage p join surah s on s.pk_id = p.surah_id "
                + "where p.item_id in (" + in + ")", (rs, n) -> new BookPassage(null, rs.getInt(1), rs.getInt(2),
                rs.getInt(3), rs.getString(4), rs.getInt(5), rs.getInt(6), rs.getObject(7, Integer.class),
                rs.getObject(8, Integer.class)));
        jdbc.query("select i.pk_id, i.number_in_book, i.text, i.page, c.title, c.pk_id, b.source_url from hadith_item i "
                + "join hadith_chapter c on c.pk_id = i.chapter_id join hadith_section s on s.pk_id = c.section_id "
                + "join hadith_book b on b.pk_id = s.book_id where i.pk_id in (" + in + ")", rs -> {
                    int id = rs.getInt(1);
                    String text = rs.getString(3);
                    whole.put(id, new DtoCollectionHadith(rs.getString(2), rs.getString(6),
                            List.of(new DtoCollectionHadithText("ar", null, rs.getString(5), text, List.of(), null,
                                    texts.text(text, List.of(), BookTexts.own(passages, null, id), 0).quran())),
                            rs.getString(7), rs.getObject(4, Integer.class), null));
                });
        return whole;
    }
}
