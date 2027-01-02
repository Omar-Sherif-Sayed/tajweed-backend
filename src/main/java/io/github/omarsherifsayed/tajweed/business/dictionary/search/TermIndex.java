package io.github.omarsherifsayed.tajweed.business.dictionary.search;

import io.github.omarsherifsayed.tajweed.business.dictionary.repository.TermRepository;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryImport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The encyclopedia of terms, gathered in memory from the titles of the dictionary's books of terms: the entries whose titles
 * are written with the same letters are one term. Nothing is written in the database, and the texts are not kept here.
 *
 * <p>Two words that differ in their vowels alone are on one page, each entry under its own title as its book writes it.
 */
@Component
@RequiredArgsConstructor
public class TermIndex {

    /** What it is made of. */
    private static final TermManifest MANIFEST = TermManifest.read();

    /** The article, and what joins a title to the sentence it was taken from. */
    private static final String ARTICLE = "ال";

    /** The article after «و». */
    private static final String JOINED_ARTICLE = "و" + ARTICLE;

    /** How far a term is from what was typed when it does not answer it. */
    private static final int NO_ANSWER = 4;

    /** Reads the titles. */
    private final TermRepository repository;

    /** What was gathered last, or {@code null} before the first time. */
    private volatile Snapshot snapshot;

    /**
     * A term.
     *
     * @param key     its words as they are searched, without the article
     * @param name    its title without vowel marks, for the lists
     * @param entries its entries: book → their numbers, the books by the year their author died
     */
    public record Term(String key, String name, Map<String, List<Integer>> entries) {

        /**
         * Its name in an address.
         *
         * @return e.g. {@code اسم-الفاعل}
         */
        public String slug() {
            return key.replace(' ', '-');
        }
    }

    /**
     * One gathering of the terms.
     *
     * @param readAt when the books were read
     * @param terms  key → term, in the order of the letters
     */
    private record Snapshot(String readAt, Map<String, Term> terms) {
    }

    /**
     * Every term, in the order of the letters.
     *
     * @return the terms
     */
    public List<Term> all() {
        return List.copyOf(current().terms().values());
    }

    /**
     * The terms that answer a search: the same words first, then those that begin with them, then those that have them.
     *
     * @param typed what was typed
     * @return the terms, the closest first
     */
    public List<Term> search(String typed) {
        String key = key(typed);
        if (key.isEmpty()) {
            return List.of();
        }
        return all().stream().filter(t -> distance(t.key(), key) < NO_ANSWER)
                .sorted(Comparator.comparingInt((Term t) -> distance(t.key(), key)).thenComparing(Term::key)).toList();
    }

    /**
     * A title as it is compared: its words without marks, without the article, and without the «و» that joins it to a sentence.
     *
     * @param title a title, or what was typed
     * @return its words, one space between them; empty when it has no Arabic letter
     */
    public static String key(String title) {
        List<String> words = new ArrayList<>(DictionaryWords.forms(unjoined(title)));
        return String.join(" ", words);
    }

    /**
     * How far a term is from what was typed.
     *
     * @param key   the term's words
     * @param typed the typed words
     * @return 0 the same, 1 it begins so, 2 a word of it begins so, 3 the letters are inside it, {@value #NO_ANSWER} none of these
     */
    private static int distance(String key, String typed) {
        if (key.equals(typed)) {
            return 0;
        }
        if (key.startsWith(typed)) {
            return 1;
        }
        return key.contains(" " + typed) ? 2 : typed.length() > 2 && key.contains(typed) ? NO_ANSWER - 1 : NO_ANSWER;
    }

    /**
     * What was gathered, gathered again when the books were read again since.
     *
     * @return the terms
     */
    private Snapshot current() {
        String readAt = repository.readAt(DictionaryImport.CODE);
        Snapshot now = snapshot;
        if (now == null || !now.readAt().equals(readAt)) {
            now = new Snapshot(readAt, gather());
            snapshot = now;
        }
        return now;
    }

    /**
     * Gathers the titles by their letters.
     *
     * @return key → term, in the order of the letters
     */
    private Map<String, Term> gather() {
        List<String> books = new ArrayList<>(MANIFEST.naming());
        books.addAll(MANIFEST.joining());
        List<TermRepository.Title> titles = repository.titles(books).stream().filter(t -> MANIFEST.allows(t.dictionary(), t.number())).toList();
        Set<String> named = new LinkedHashSet<>();
        titles.stream().filter(t -> MANIFEST.naming().contains(t.dictionary()) || isOneWord(t.head())).map(t -> key(t.head())).forEach(named::add);
        Map<String, Map<String, List<Integer>>> entries = new TreeMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        for (TermRepository.Title t : titles) {
            String key = key(t.head());
            if (key.isEmpty() || !named.contains(key)) {
                continue;
            }
            entries.computeIfAbsent(key, k -> new LinkedHashMap<>()).computeIfAbsent(t.dictionary(), d -> new ArrayList<>()).add(t.number());
            if (MANIFEST.naming().contains(t.dictionary())) {
                names.merge(key, plain(t.head()), (first, next) -> first.startsWith(ARTICLE) || !next.startsWith(ARTICLE) ? first : next);
            }
        }
        for (TermRepository.Title t : titles) {
            String key = key(t.head());
            if (entries.containsKey(key)) {
                names.putIfAbsent(key, plain(t.head()));
            }
        }
        Map<String, Term> terms = new LinkedHashMap<>();
        entries.forEach((key, found) -> terms.put(key, new Term(key, names.get(key), Collections.unmodifiableMap(found))));
        return terms;
    }

    /**
     * Whether a title is one word with the article, as a term of fiqh is written.
     *
     * @param head the title
     * @return {@code true} for «الشفعة» and «والشفعة»
     */
    private static boolean isOneWord(String head) {
        String title = unjoined(head);
        return plain(title).startsWith(ARTICLE) && DictionaryWords.of(title).size() == 1 && !key(title).startsWith(ARTICLE);
    }

    /**
     * A title without vowel marks and without the «و» that joins it to a sentence, one space between its words.
     *
     * @param head the title
     * @return its letters
     */
    private static String plain(String head) {
        return unjoined(head).strip().replaceAll("[:.،]+$", "").replaceAll("\\s+", " ");
    }

    /**
     * A title without its marks, and without «و» before the article.
     *
     * @param head the title
     * @return the same letters, or those after the «و»
     */
    private static String unjoined(String head) {
        String letters = head.replaceAll("[\\p{Mn}ـ]", "").strip();
        return letters.startsWith(JOINED_ARTICLE) && letters.length() > JOINED_ARTICLE.length() + 1 ? letters.substring(1) : letters;
    }
}
