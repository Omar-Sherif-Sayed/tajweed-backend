package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/**
 * The file the roots of the Quran's words are read from, as {@value #FILE} describes it: its checksum and counts only —
 * the file itself is never in the repository.
 *
 * @param about     what the list is
 * @param name      the project, as it is credited
 * @param version   its release
 * @param url       its address, linked wherever the roots are used, as its terms ask
 * @param licence   its licence and copyright notice
 * @param sha256    the file's checksum
 * @param ayahs     the ayahs it holds
 * @param words     the words it holds
 * @param wordRoots the words that have a root, a word with two counted twice
 * @param roots     the different roots
 * @param joined    the words it writes as one and our text as two
 */
public record WordRootManifest(String about, String name, String version, String url, String licence, String sha256,
                               int ayahs, int words, int wordRoots, int roots, List<Joined> joined) {

    /** The list. */
    public static final String FILE = "content/reviewed/word-roots.json";

    /**
     * A word the file writes as one and our text as two («بعد ما»). Its root goes to the first of the two.
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @param word  the word's number in the file, from 1
     */
    public record Joined(int surah, int ayah, int word) {
    }

    /**
     * Reads the list.
     *
     * @return the list
     */
    public static WordRootManifest read() {
        try (InputStream in = WordRootManifest.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, WordRootManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }
}
