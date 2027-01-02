package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import java.io.IOException;
import java.io.InputStream;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * What the dictionary's books hold and the application does not show, as {@value #FILE} says it: codes, numbers and places only,
 * never a word of a book. It never enters the database, so that no page and no search meets it.
 *
 * @param about    what the file is
 * @param waiting  the codes of the books that wait, whole, until they are read
 * @param entries  the numbers of the entries left out, by book
 * @param passages the passages left out of entries that stay, by book
 */
public record DictionaryHiding(String about, List<String> waiting, Map<String, List<Integer>> entries, Map<String, List<Passage>> passages) {

    /** The file. */
    public static final String FILE = "content/reviewed/dictionary-hidden.json";

    /** What stands in a text in place of a passage (the author's words, 2026-12-30; for these books, 2027-01-02). */
    public static final String PHRASE = "[غير ظاهر لتعارضه مع سياسات الموقع]";

    /**
     * A passage left out.
     *
     * @param number its entry's number
     * @param start  where it begins in the entry's text, as the file has it
     * @param end    where it ends
     */
    public record Passage(int number, int start, int end) {
    }

    /**
     * Reads the file.
     *
     * @return what it says
     */
    public static DictionaryHiding read() {
        try (InputStream in = DictionaryHiding.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, DictionaryHiding.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }

    /**
     * Nothing hidden.
     *
     * @return an empty list of every kind
     */
    public static DictionaryHiding none() {
        return new DictionaryHiding("none", List.of(), Map.of(), Map.of());
    }

    /**
     * The entries of a book that are left out.
     *
     * @param code the book's code
     * @return their numbers
     */
    public List<Integer> entriesOf(String code) {
        return entries.getOrDefault(code, List.of());
    }

    /**
     * What is left out of a book, in a few letters: another list gives other letters, and the book is read again.
     *
     * @param code the book's code
     * @return the letters
     */
    public String mark(String code) {
        return Integer.toHexString((entriesOf(code) + "|" + passages.getOrDefault(code, List.of())).hashCode());
    }

    /**
     * A text without its hidden passages.
     *
     * @param code    the book's code
     * @param number  the entry's number
     * @param text    its text, as the file has it
     * @param instead what stands in the place of each passage
     * @return the text; the same one when nothing of it is hidden
     */
    public String apply(String code, int number, String text, String instead) {
        StringBuilder shown = new StringBuilder(text);
        int next = text.length();
        for (Passage p : passages.getOrDefault(code, List.of()).stream().filter(p -> p.number() == number)
                .sorted(Comparator.comparingInt(Passage::start).reversed()).toList()) {
            DictionaryImport.check(0 <= p.start() && p.start() < p.end() && p.end() <= next && atEdge(text, p.start()) && atEdge(text, p.end()),
                    "the passage at " + p.start() + " of " + code + "-" + number);
            shown.replace(p.start(), p.end(), instead);
            next = p.start();
        }
        return shown.toString();
    }

    /**
     * Whether a place is between two words.
     *
     * @param text the text
     * @param at   the place
     * @return {@code false} when a letter stands on both its sides
     */
    private static boolean atEdge(String text, int at) {
        return at == 0 || at == text.length() || !inWord(text.charAt(at - 1)) || !inWord(text.charAt(at));
    }

    /**
     * Whether a sign is of a word.
     *
     * @param c the sign
     * @return {@code true} for a letter, a digit and a mark over a letter
     */
    private static boolean inWord(char c) {
        return Character.isLetterOrDigit(c) || Character.getType(c) == Character.NON_SPACING_MARK;
    }
}
