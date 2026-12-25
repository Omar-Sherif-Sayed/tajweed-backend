package io.github.omarsherifsayed.tajweed.business.dictionary.search;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The words of the dictionary as they are searched — the same rules for what is indexed and for what is typed. The text
 * itself is never changed: a word keeps its place in it, so that it can be tinted where it stands.
 *
 * <p>The rules: vowel marks, the small alef and the tatweel do not count; أ إ آ ٱ are ا, ؤ is و, ئ and ى are ي, ة is ه; a
 * leading «ال» is left out, except in «الله», «اللهم», «الذي» and «التي»; «والكتاب», «بالكتاب», «للكتاب» are also found as
 * «كتاب». Digits and signs separate words.
 */
public final class DictionaryWords {

    /** Changes when the rules change, so that the books are indexed again. */
    public static final String VERSION = "w1";

    /** The sign before the words of an entry's title in the index. */
    private static final char HEAD = '^';

    /** The last position a {@code tsvector} can hold. */
    private static final int LAST_POSITION = 16383;

    /** The article. */
    private static final String ARTICLE = "ال";

    /** Words whose «ال» is part of them. */
    private static final Set<String> WHOLE = Set.of("الله", "اللهم", "الذي", "التي");

    /** The letters that may stand before the article: و, ف, ب, ك. */
    private static final String BEFORE_ARTICLE = "وفبك";

    /** The fewest letters left after a leading «ال». */
    private static final int LEFT_AFTER_ARTICLE = 2;

    /** The fewest letters left after «وال», «بال», «لل» …, where the letters may well belong to the word. */
    private static final int LEFT_AFTER_PREFIX = 3;

    /** The letters of a word that is a root written short («مد»). */
    private static final int SHORT_ROOT = 2;

    /**
     * Not instantiated: static methods only.
     */
    private DictionaryWords() {
    }

    /**
     * A word in its place.
     *
     * @param start where it starts in the text
     * @param end   where it ends (after its last mark)
     * @param form  how it is searched
     * @param extra the form without what is joined to its beginning («والكتاب» → «كتاب»), or {@code null}
     */
    public record Word(int start, int end, String form, String extra) {

        /**
         * Whether a searched form is this word.
         *
         * @param searched the form
         * @return {@code true} when it is
         */
        public boolean is(String searched) {
            return form.equals(searched) || searched.equals(extra);
        }
    }

    /**
     * The words of a text, in order.
     *
     * @param text the text, with or without tashkeel
     * @return its words
     */
    public static List<Word> of(String text) {
        List<Word> words = new ArrayList<>();
        StringBuilder letters = new StringBuilder();
        int start = 0;
        for (int i = 0; i <= text.length(); i++) {
            char c = i < text.length() ? text.charAt(i) : ' ';
            if (isLetter(c)) {
                if (letters.isEmpty()) {
                    start = i;
                }
                letters.append(fold(c));
            } else if (!isMark(c) && !letters.isEmpty()) {
                String word = letters.toString();
                words.add(new Word(start, i, withoutArticle(word), extra(word)));
                letters.setLength(0);
            }
        }
        return words;
    }

    /**
     * The forms of a query, or of a title: its words; letters written apart («ر ك ن») are one word.
     *
     * @param text what was typed
     * @return the forms, in order
     */
    public static List<String> forms(String text) {
        List<Word> words = of(text);
        if (words.size() > 1 && words.stream().allMatch(w -> w.form().length() == 1)) {
            return List.of(String.join("", words.stream().map(Word::form).toList()));
        }
        return words.stream().map(Word::form).toList();
    }

    /**
     * The index of an entry, as PostgreSQL reads a {@code tsvector}: the words of the text with their positions, and the
     * title — each of its words, and the whole of it — under {@value #HEAD}, so that a title is found by the index alone.
     *
     * @param head the entry's title; empty for a chapter's introduction, whose title is not a word
     * @param text its text
     * @return e.g. {@code '^ركن' 'اعتمد':3 'ركن':1}
     */
    public static String vector(String head, String text) {
        Map<String, Set<Integer>> positions = new TreeMap<>();
        List<String> title = forms(head);
        title.forEach(f -> positions.put(HEAD + f, Set.of()));
        if (title.size() > 1) {
            positions.put(HEAD + String.join(" ", title), Set.of());
        }
        int position = 0;
        for (Word w : of(text)) {
            position = Math.min(position + 1, LAST_POSITION);
            positions.computeIfAbsent(w.form(), k -> new TreeSet<>()).add(position);
            if (w.extra() != null) {
                positions.computeIfAbsent(w.extra(), k -> new TreeSet<>()).add(position);
            }
        }
        StringBuilder out = new StringBuilder();
        positions.forEach((form, at) -> {
            out.append(out.isEmpty() ? "" : " ").append('\'').append(form).append('\'');
            if (!at.isEmpty()) {
                out.append(':').append(String.join(",", at.stream().map(String::valueOf).toList()));
            }
        });
        return out.toString();
    }

    /**
     * The query for an entry's title: the whole of what was typed.
     *
     * @param forms the forms of the query
     * @return a {@code tsquery}
     */
    public static String headQuery(List<String> forms) {
        return "'" + HEAD + String.join(" ", forms) + "'";
    }

    /**
     * The query for the text.
     *
     * @param forms    the forms of the query
     * @param together {@code true} for the words one after another, {@code false} for all of them anywhere
     * @return a {@code tsquery}
     */
    public static String textQuery(List<String> forms, boolean together) {
        return String.join(together ? " <-> " : " & ", forms.stream().map(f -> "'" + f + "'").toList());
    }

    /**
     * The roots a single typed word may be: the hamza written «أ» as in the books' root lists, a short root doubled
     * («مد» → «مدد»), and an alef put back to و or ي («قال» → «قول», «قيل»).
     *
     * @param text what was typed
     * @return the possible roots, none when more than one word was typed
     */
    public static List<String> roots(String text) {
        List<String> forms = forms(text);
        if (forms.size() != 1) {
            return List.of();
        }
        Set<String> roots = new LinkedHashSet<>();
        String form = forms.getFirst();
        StringBuilder typed = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (isLetter(c)) {
                typed.append("ءؤئإآٱأ".indexOf(c) >= 0 ? 'أ' : fold(c));
            }
        }
        addRoot(roots, typed.toString());
        addRoot(roots, form.replace('ء', 'أ'));
        for (String to : List.of("أ", "و", "ي")) {
            if (form.indexOf('ا') >= 0) {
                addRoot(roots, form.replace("ا", to));
            }
        }
        return List.copyOf(roots);
    }

    /**
     * Where the query stands in a text: the words one after another; when they stand so nowhere, each of them.
     *
     * @param words the text's words
     * @param forms the forms of the query
     * @return the places, in order: indexes of the first and last word of each
     */
    public static List<int[]> find(List<Word> words, List<String> forms) {
        List<int[]> found = new ArrayList<>();
        if (forms.isEmpty()) {
            return found;
        }
        for (int i = 0; i + forms.size() <= words.size(); i++) {
            int k = 0;
            while (k < forms.size() && words.get(i + k).is(forms.get(k))) {
                k++;
            }
            if (k == forms.size()) {
                found.add(new int[] {i, i + k - 1});
                i += k - 1;
            }
        }
        if (found.isEmpty() && forms.size() > 1) {
            for (int i = 0; i < words.size(); i++) {
                if (forms.stream().anyMatch(words.get(i)::is)) {
                    found.add(new int[] {i, i});
                }
            }
        }
        return found;
    }

    /**
     * Adds a possible root, doubled when it has two letters.
     *
     * @param roots the roots so far
     * @param root  the possible root
     */
    private static void addRoot(Set<String> roots, String root) {
        roots.add(root.length() == SHORT_ROOT ? root + root.charAt(1) : root);
    }

    /**
     * A word without its leading article.
     *
     * @param word the tidied word
     * @return the same word, or what follows «ال»
     */
    private static String withoutArticle(String word) {
        return word.startsWith(ARTICLE) && !WHOLE.contains(word)
                && word.length() - ARTICLE.length() >= LEFT_AFTER_ARTICLE ? word.substring(ARTICLE.length()) : word;
    }

    /**
     * A word without a joined و ف ب ك and the article, or without «لل».
     *
     * @param word the tidied word
     * @return the shorter form, or {@code null} when there is none
     */
    private static String extra(String word) {
        if ("لله".equals(word)) {
            return "الله";
        }
        if (word.startsWith("لل") && word.length() - ARTICLE.length() >= LEFT_AFTER_PREFIX) {
            return word.substring(ARTICLE.length());
        }
        if (word.length() > 1 && BEFORE_ARTICLE.indexOf(word.charAt(0)) >= 0 && word.startsWith(ARTICLE, 1)) {
            String rest = word.substring(1);
            if (WHOLE.contains(rest)) {
                return rest;
            }
            return rest.length() - ARTICLE.length() >= LEFT_AFTER_PREFIX ? withoutArticle(rest) : null;
        }
        return null;
    }

    /**
     * Whether a character is a letter of an Arabic word (the tatweel is not).
     *
     * @param c a character
     * @return {@code true} for ء – ي and ٱ
     */
    private static boolean isLetter(char c) {
        return c >= 'ء' && c <= 'ي' && c != 'ـ' || c == 'ٱ';
    }

    /**
     * Whether a character stands inside a word without being a letter: a vowel mark, the small alef, a sign of the
     * mushaf, the tatweel or an invisible joiner.
     *
     * @param c a character
     * @return {@code true} when it does not end the word
     */
    private static boolean isMark(char c) {
        return c == 'ـ' || c == '\u200c' || c == '\u200d' || c >= '\u0600' && c <= '\u06ff'
                && Character.getType(c) == Character.NON_SPACING_MARK;
    }

    /**
     * The letter a letter is searched as.
     *
     * @param c a letter
     * @return the same letter, or its plain form
     */
    private static char fold(char c) {
        return switch (c) {
            case 'أ', 'إ', 'آ', 'ٱ' -> 'ا';
            case 'ؤ' -> 'و';
            case 'ئ', 'ى' -> 'ي';
            case 'ة' -> 'ه';
            default -> c;
        };
    }
}
