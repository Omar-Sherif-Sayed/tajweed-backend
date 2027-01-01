package io.github.omarsherifsayed.tajweed.business.hadith.repository;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the texts of every hadith for the indexes in memory. The long texts are handed on one by one as they are read, never held together as they are stored.
 */
@Repository
@RequiredArgsConstructor
public class HadithSearchRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The last state of sunnah.com's sync.
     *
     * @return its status and the time it finished, or an empty text before the first one
     */
    public String sunnahSync() {
        return jdbc.query("select status, last_finished_at from content_sync where code = 'SUNNAH_COM'",
                rs -> rs.next() ? rs.getString(1) + " " + rs.getString(2) : "");
    }

    /**
     * The last state of the syncs of sunnah.com and of HadeethEnc.
     *
     * @return their states and the times they finished
     */
    public String syncs() {
        return jdbc.queryForObject("select coalesce(string_agg(status || ' ' || last_finished_at, ' ' order by code), '') "
                + "from content_sync where code in ('SUNNAH_COM', 'HADEETHENC')", String.class);
    }

    /**
     * Which books that are not sunnah.com's are in the database, and in which state.
     *
     * @return their codes, each with its checksum
     */
    public String editions() {
        return jdbc.queryForObject("select coalesce(string_agg(code || sha256, ' ' order by pk_id), '') from hadith_book", String.class);
    }

    /**
     * The books of sunnah.com's collections, those without a hadith too.
     *
     * @return the books, in the collections' order
     */
    public List<Shelved> sunnahBooks() {
        return jdbc.query("select b.pk_id, c.name, "
                + "(select title from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'ar'), "
                + "(select title from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'en'), "
                + "b.book_number, "
                + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'ar'), "
                + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'en'), "
                + "b.hadith_start_number, b.hadith_end_number, "
                + "(select count(*) from sunnah_hadith h where h.book_id = b.pk_id) "
                + "from sunnah_book b join sunnah_collection c on c.pk_id = b.collection_id "
                + "order by c.position, b.position", (rs, n) -> new Shelved(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        new DtoHadithBook(rs.getString(5), rs.getString(6), rs.getString(7), rs.getObject(8, Integer.class),
                                rs.getObject(9, Integer.class), rs.getInt(10))));
    }

    /**
     * The texts of a book of sunnah.com's in some languages.
     *
     * @param book      its key
     * @param languages the languages' codes
     * @param each      told each text: its hadith's row, its language and the text
     */
    public void sunnahTexts(int book, List<String> languages, TextReader each) {
        jdbc.query("select t.hadith_id, t.language, t.body from sunnah_hadith_text t "
                + "join sunnah_hadith h on h.pk_id = t.hadith_id where h.book_id = ? and t.language = any (?)",
                rs -> {
                    each.read(rs.getInt(1), rs.getString(2), rs.getString(3));
                }, book, languages.toArray(String[]::new));
    }

    /**
     * The hadiths of a book of sunnah.com's with their numbers.
     *
     * @param book its key
     * @return row and number, in order
     */
    public List<Keyed<String>> sunnahNumbers(int book) {
        return jdbc.query("select pk_id, hadith_number from sunnah_hadith where book_id = ? order by position",
                (rs, n) -> new Keyed<>(rs.getInt(1), rs.getString(2)), book);
    }

    /**
     * The sections of the books that are not sunnah.com's.
     *
     * @return the sections, in the books' order
     */
    public List<Shelved> sections() {
        return jdbc.query("select s.pk_id, replace(lower(b.code), '_', '-'), b.title, coalesce(s.number_in_book, 0), s.title, "
                + "(select count(*) from hadith_item i join hadith_chapter c on c.pk_id = i.chapter_id "
                + "where c.section_id = s.pk_id) from hadith_section s join hadith_book b on b.pk_id = s.book_id "
                + "order by b.pk_id, s.position", (rs, n) -> new Shelved(rs.getInt(1), rs.getString(2), rs.getString(3), null,
                        new DtoHadithBook(rs.getString(4), rs.getString(5), null, null, null, rs.getInt(6))));
    }

    /**
     * The texts of the books that are not sunnah.com's, in their order.
     *
     * @param each told each text
     */
    public void sectionTexts(SectionTextReader each) {
        jdbc.query("select i.pk_id, c.section_id, coalesce(i.number_in_book, ''), i.text from hadith_item i "
                + "join hadith_chapter c on c.pk_id = i.chapter_id join hadith_section s on s.pk_id = c.section_id "
                + "order by s.book_id, s.position, c.position, i.position", rs -> {
                    each.read(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4));
                });
    }

    /**
     * The Arabic hadiths that HadeethEnc explains.
     *
     * @param each told each one: its number there, its language and the text
     */
    public void hadeethEncExplained(TextReader each) {
        jdbc.query("select hadith_id, hadeeth from hadeethenc_hadith_text where language = 'ar' and explanation <> ''", rs -> {
            each.read(rs.getInt(1), "ar", rs.getString(2));
        });
    }

    /**
     * HadeethEnc's hadiths in Arabic and in one language more, each with its title.
     *
     * @param language the language
     * @param each     told each one: its number there, its title and the text
     */
    public void hadeethEncTexts(String language, TextReader each) {
        jdbc.query("select hadith_id, title, hadeeth from hadeethenc_hadith_text where language in ('ar', ?)", rs -> {
            each.read(rs.getInt(1), rs.getString(2), rs.getString(3));
        }, language);
    }

    /** Is told the texts one by one. */
    @FunctionalInterface
    public interface TextReader {

        /**
         * A text.
         *
         * @param hadith its hadith
         * @param with   what comes with it: its language, or its title
         * @param text   the text as stored
         */
        void read(int hadith, String with, String text);
    }

    /** Is told the texts of the sections one by one. */
    @FunctionalInterface
    public interface SectionTextReader {

        /**
         * A text.
         *
         * @param item    its key
         * @param section its section's key
         * @param number  its number in the book, or an empty text
         * @param text    the text as stored
         */
        void read(int item, int section, String number, String text);
    }

    /**
     * A book with its collection.
     *
     * @param id         its key
     * @param collection the collection's name in the addresses
     * @param titleAr    the collection's Arabic title
     * @param titleEn    its English title, or {@code null}
     * @param book       the book
     */
    public record Shelved(int id, String collection, String titleAr, String titleEn, DtoHadithBook book) {
    }
}
