package io.github.omarsherifsayed.tajweed.business.dictionary.search;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * What the encyclopedia of terms is made of, as {@value #FILE} says it: codes and numbers only, never a text.
 *
 * @param about    what the file is
 * @param naming   the codes of the books whose every entry is a term
 * @param joining  the codes of the books of the words of fiqh: an entry joins a term that is there, or is one when its title
 *                 is a single word with the article
 * @param hidden   the numbers of the entries that are never shown in the encyclopedia, by book
 * @param notTerms the numbers of the entries whose title is a heading or a piece of a sentence, by book
 */
public record TermManifest(String about, List<String> naming, List<String> joining, Map<String, List<Integer>> hidden,
                           Map<String, List<Integer>> notTerms) {

    /** The file. */
    public static final String FILE = "content/reviewed/terms.json";

    /**
     * Reads the file.
     *
     * @return what it says
     */
    public static TermManifest read() {
        try (InputStream in = TermManifest.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, TermManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }

    /**
     * Whether an entry may be in the encyclopedia.
     *
     * @param dictionary its book's code
     * @param number     its number
     * @return {@code false} when it is hidden or its title is not a term
     */
    public boolean allows(String dictionary, int number) {
        return !hidden.getOrDefault(dictionary, List.of()).contains(number) && !notTerms.getOrDefault(dictionary, List.of()).contains(number);
    }
}
