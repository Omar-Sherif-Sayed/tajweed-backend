package io.github.omarsherifsayed.tajweed.business.meaning.search;

import io.github.omarsherifsayed.tajweed.business.dictionary.search.CorpusWords;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Finds a phrase a book quotes, in modern spelling, among the words of our text, in the spelling of the mushaf.
 *
 * <p>Both are reduced to their letters without the alifs, the hamzas and the tashkeel, and compared without their spaces («يا أيها»
 * is one word in the mushaf), from the start of a word — or after a prefix of one or two letters — to the end of a word. What
 * is not found so is looked for by the strong consonants alone («مولانا», «مولىنا»), then, for one word, without its «ال»: these two
 * only count when the ayah has one such place. A phrase that is not found stays without a place; nothing is guessed.
 */
public final class AyahPhrase {

    /** The letters a word may have before it, written together with it. */
    private static final String PREFIXES = "وفبلك";

    /** How many of them. */
    private static final int LONGEST_PREFIX = 2;

    /** How many consonants a phrase must have to be looked for by them alone. */
    private static final int FEWEST_CONSONANTS = 2;

    /** The definite article. */
    private static final String ARTICLE = "ال";

    /**
     * A place in the text.
     *
     * @param first the first word
     * @param last  the last word
     */
    public record Place(int first, int last) {
    }

    /** Not made. */
    private AyahPhrase() {
    }

    /**
     * The place of a phrase.
     *
     * @param parts  the text's parts between its spaces; the pause marks among them are passed over
     * @param phrase the phrase, as the book writes it
     * @return its first place, or {@code null} when it is not found
     */
    public static Place find(List<String> parts, String phrase) {
        List<Place> places = places(parts, phrase, AyahPhrase::letters);
        if (!places.isEmpty()) {
            return places.getFirst();
        }
        String[] words = phrase.strip().split("\\s+");
        String bare = words.length == 1 ? withoutArticle(words[0]) : "";
        places = consonants(phrase).length() < FEWEST_CONSONANTS ? List.of()
                : places(parts, phrase, AyahPhrase::consonants);
        if (places.size() != 1 && !bare.isEmpty()) {
            places = places(parts, bare, AyahPhrase::letters);
        }
        return places.size() == 1 ? places.getFirst() : null;
    }

    /**
     * Every place of a phrase, in one way of reducing the words.
     *
     * @param parts  the text's parts
     * @param phrase the phrase
     * @param reduce the way
     * @return the places, one for each word it starts at
     */
    private static List<Place> places(List<String> parts, String phrase, UnaryOperator<String> reduce) {
        // Word by word, as the ayah: two lams that meet between two words are not one.
        String wanted = Arrays.stream(phrase.strip().split("\\s+")).map(reduce).collect(Collectors.joining());
        List<Place> places = new ArrayList<>();
        if (wanted.isEmpty()) {
            return places;
        }
        List<Integer> at = new ArrayList<>();
        List<String> words = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            if (CorpusWords.isWord(parts.get(i))) {
                at.add(i);
                words.add(reduce.apply(parts.get(i)));
            }
        }
        for (int s = 0; s < words.size(); s++) {
            int end = end(words, s, wanted);
            if (end >= 0) {
                places.add(new Place(at.get(s), at.get(end)));
            }
        }
        return places;
    }

    /**
     * The word a phrase ends with when it starts in a given word.
     *
     * @param words  the reduced words
     * @param start  the word it starts in
     * @param wanted the reduced phrase
     * @return the last word, or -1 when it is not there
     */
    private static int end(List<String> words, int start, String wanted) {
        String first = words.get(start);
        for (int cut = 0; cut <= LONGEST_PREFIX && cut < first.length(); cut++) {
            if (cut > 0 && PREFIXES.indexOf(first.charAt(cut - 1)) < 0) {
                break;
            }
            StringBuilder joined = new StringBuilder(first.substring(cut));
            int last = start;
            while (joined.length() < wanted.length() && last + 1 < words.size()) {
                joined.append(words.get(++last));
            }
            if (joined.toString().equals(wanted)) {
                return last;
            }
        }
        return -1;
    }

    /**
     * The letters of a text without its alifs and hamzas; a doubled lam is one, as the mushaf writes «الليل» with one.
     *
     * @param text the text
     * @return its letters
     */
    private static String letters(String text) {
        StringBuilder kept = new StringBuilder();
        for (char c : text.replace('ى', 'ي').toCharArray()) {
            kept.append(c == 'و' || c == 'ي' ? String.valueOf(c) : CorpusWords.consonants(String.valueOf(c)));
        }
        return kept.toString().replace("لل", "ل");
    }

    /**
     * The strong consonants of a text, a doubled lam as one.
     *
     * @param text the text
     * @return its consonants
     */
    private static String consonants(String text) {
        return CorpusWords.consonants(text).replace("لل", "ل");
    }

    /**
     * A word without its article.
     *
     * @param word the word, with its tashkeel
     * @return the bare word, or an empty text when it has no article
     */
    private static String withoutArticle(String word) {
        String plain = word.codePoints().filter(c -> Character.getType(c) == Character.OTHER_LETTER)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
        return plain.startsWith(ARTICLE) ? plain.substring(ARTICLE.length()) : "";
    }
}
