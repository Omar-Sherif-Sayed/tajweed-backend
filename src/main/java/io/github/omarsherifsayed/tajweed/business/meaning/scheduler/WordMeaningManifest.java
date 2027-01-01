package io.github.omarsherifsayed.tajweed.business.meaning.scheduler;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * The two books the meanings of an ayah's words are read from, as {@value #FILE} describes them: names, versions and counts
 * only — no line of their text is in the repository.
 *
 * @param about    what the list is
 * @param quranEnc the book that comes from QuranEnc's API
 * @param entries  the book of the dictionary whose entries name their ayah
 */
public record WordMeaningManifest(String about, QuranEncBook quranEnc, EntryBook entries) {

    /** The list. */
    public static final String FILE = "content/reviewed/word-meanings.json";

    /**
     * A book of QuranEnc that explains the words under each ayah.
     *
     * @param key       its key in QuranEnc's API
     * @param code      its code in ours
     * @param title     its title
     * @param version   the version its page showed when the text was read, as the API lists none
     * @param updatedOn the date that page gave
     * @param readOn    when it was read
     * @param url       its page
     * @param sha256    the checksum of the text that has this version ({@link WordMeaningSync})
     * @param ayahs     the ayahs that have a meaning in it
     */
    public record QuranEncBook(String key, String code, String title, String version, String updatedOn, String readOn,
                               String url, String sha256, int ayahs) {
    }

    /**
     * A book of the dictionary whose chapters name a surah and an ayah.
     *
     * @param dictionary its code
     * @param numbered   its entries that carry an ayah's number
     * @param placed     those whose phrase is found in that ayah
     * @param surahs     the surah names it writes otherwise than we do, with their numbers
     */
    public record EntryBook(String dictionary, int numbered, int placed, Map<String, Integer> surahs) {
    }

    /**
     * Reads the list.
     *
     * @return the list
     */
    public static WordMeaningManifest read() {
        try (InputStream in = WordMeaningManifest.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, WordMeaningManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }
}
