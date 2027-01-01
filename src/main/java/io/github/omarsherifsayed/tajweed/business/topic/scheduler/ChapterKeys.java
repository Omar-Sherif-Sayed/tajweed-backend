package io.github.omarsherifsayed.tajweed.business.topic.scheduler;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Finds the chapters the lists of the topics and of the Lives name: {@code collection/book/chapter_key} of sunnah.com
 * ({@code bukhari/81/42.00}), {@code CODE/section/position} of the other books of hadith ({@code SUNAN_DARIMI/20/79}, and
 * {@code SUNAN_DARIMI/0/32} for an introduction, which has no number) and
 * {@code CODE/position} of the scholars' books ({@code TADHKIRA/114}).
 */
@Component
@RequiredArgsConstructor
public class ChapterKeys {

    /** The database. */
    private final JdbcTemplate jdbc;

    /** The tables a chapter's book is in; the name begins its column in the tables that point to it. */
    public enum Shelf {

        /** The collections of sunnah.com. */
        SUNNAH,

        /** The other books of hadith. */
        HADITH,

        /** The books of the scholars, kept with those of duas. */
        BOOK;

        /**
         * The tables a key points into.
         *
         * @param key a key of a list
         * @return the tables
         */
        static Shelf of(String key) {
            if (!Character.isUpperCase(key.charAt(0))) {
                return SUNNAH;
            }
            return key.indexOf('/') == key.lastIndexOf('/') ? BOOK : HADITH;
        }
    }

    /**
     * A chapter found.
     *
     * @param shelf the tables its book is in
     * @param id    its row
     */
    public record Found(Shelf shelf, int id) {
    }

    /**
     * Finds a chapter.
     *
     * @param key its key
     * @return the chapter, or empty when it is not stored
     */
    public Optional<Found> find(String key) {
        String[] k = key.split("/");
        Shelf shelf = Shelf.of(key);
        return (switch (shelf) {
            case BOOK -> jdbc.queryForList("select c.pk_id from book_chapter c join book b on b.pk_id = c.book_id where b.code = ? "
                    + "and c.position = ?", Integer.class, k[0], Integer.valueOf(k[1]));
            case HADITH -> jdbc.queryForList("select c.pk_id from hadith_chapter c join hadith_section s on s.pk_id = c.section_id "
                    + "join hadith_book b on b.pk_id = s.book_id where b.code = ? and coalesce(s.number_in_book, 0) = ? and c.position = ?",
                    Integer.class, k[0], Integer.valueOf(k[1]), Integer.valueOf(k[2]));
            case SUNNAH -> jdbc.queryForList("select c.pk_id from sunnah_chapter c join sunnah_book b on b.pk_id = c.book_id "
                    + "join sunnah_collection l on l.pk_id = b.collection_id where l.name = ? and b.book_number = ? "
                    + "and c.chapter_key = ?", Integer.class, k[0], k[1], k[2]);
        }).stream().findFirst().map(id -> new Found(shelf, id));
    }
}
