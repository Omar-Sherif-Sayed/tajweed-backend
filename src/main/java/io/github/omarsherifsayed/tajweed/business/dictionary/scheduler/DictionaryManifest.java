package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import io.github.omarsherifsayed.tajweed.business.dictionary.enums.DictionaryCategory;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/**
 * The books of the dictionary and the files they are read from, as {@value #FILE} lists them: names, counts and
 * checksums only — the texts are never in the repository.
 *
 * @param about        what the file is
 * @param source       the project the files come from
 * @param dictionaries the books, in the order they are shown
 */
public record DictionaryManifest(String about, Source source, List<Book> dictionaries) {

    /** The list. */
    public static final String FILE = "content/reviewed/dictionaries.json";

    /**
     * The project the files come from.
     *
     * @param name    its name, as it asks to be credited
     * @param url     its address
     * @param licence the licence of its structure
     * @param version its release
     * @param commit  the commit the checksums were taken at
     */
    public record Source(String name, String url, String licence, String version, String commit) {
    }

    /**
     * One book.
     *
     * @param code           its code, which is also its folder
     * @param category       its kind
     * @param title          its title
     * @param author         its author
     * @param deathYearHijri the year its author died
     * @param edition        the printed edition, or {@code null}
     * @param publisher      that edition's publisher, or {@code null}
     * @param sourceUrl      the page of the edition the project copied from
     * @param entryCount     its entries, without those whose text is empty in the source
     * @param files          its files, in the book's order
     */
    public record Book(String code, DictionaryCategory category, String title, String author, int deathYearHijri,
                       String edition, String publisher, String sourceUrl, int entryCount, List<BookFile> files) {
    }

    /**
     * One file of a book.
     *
     * @param path    its path in the project
     * @param entries the entries it holds
     * @param sha256  its checksum
     */
    public record BookFile(String path, int entries, String sha256) {

        /**
         * The file's own name.
         *
         * @return e.g. {@code 01.json}
         */
        public String name() {
            return path.substring(path.lastIndexOf('/') + 1);
        }
    }

    /**
     * Reads the list.
     *
     * @return the list
     */
    public static DictionaryManifest read() {
        try (InputStream in = DictionaryManifest.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, DictionaryManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }
}
