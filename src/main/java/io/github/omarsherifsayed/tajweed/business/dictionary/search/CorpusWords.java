package io.github.omarsherifsayed.tajweed.business.dictionary.search;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the file of the Quranic Arabic Corpus: the words of every ayah, each with its roots. The file writes Arabic in
 * the letters of Buckwalter's alphabet; only the roots are turned into Arabic, and the words' consonants, to prove that a
 * word of the file is the word at the same place in our text. The words themselves are never shown.
 */
public final class CorpusWords {

    /** A line of the file: {@code (surah:ayah:word:segment)}, the segment, its kind, its features. */
    private static final Pattern LINE = Pattern.compile("\\((\\d+):(\\d+):(\\d+):(\\d+)\\)\t([^\t]*)\t[^\t]*\t(.*)");

    /** The root among the features. */
    private static final Pattern ROOT = Pattern.compile("ROOT:([^|]+)");

    /** The letters of a root in the file. */
    private static final String LATIN = "AbtvjHxd*rzs$SDTZEgfqklmnhwy";

    /** The same letters in Arabic; the dictionary writes every hamza of a root as «أ». */
    private static final String ARABIC = "أبتثجحخدذرزسشصضطظعغفقكلمنهوي";

    /** The letters both spellings always write alike: every one but the hamza, the alif, the waw and the ya. */
    private static final String STRONG = "بتثجحخدذرزسشصضطظعغفقكلمنه";

    /** What one surah's number is multiplied by, to number its ayahs. */
    private static final int AYAHS = 1000;

    /**
     * Not instantiated: static methods only.
     */
    private CorpusWords() {
    }

    /**
     * A word of the file.
     *
     * @param consonants its strong consonants, in Arabic
     * @param roots      its roots, in Arabic; none for a particle or a pronoun
     */
    public record Word(String consonants, Set<String> roots) {
    }

    /**
     * The words of the file, by ayah.
     *
     * @param file the file
     * @return the words of each ayah, in order, by {@link #key}
     */
    public static Map<Integer, List<Word>> read(String file) {
        Map<Integer, List<Word>> ayahs = new HashMap<>();
        file.lines().forEach(line -> {
            Matcher m = LINE.matcher(line);
            if (!m.matches()) {
                return;
            }
            List<Word> words = ayahs.computeIfAbsent(key(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))),
                    k -> new ArrayList<>());
            int number = Integer.parseInt(m.group(3));
            Set<String> roots = new LinkedHashSet<>();
            Matcher root = ROOT.matcher(m.group(6));
            while (root.find()) {
                roots.add(arabic(root.group(1)));
            }
            String consonants = fromLatin(m.group(5));
            if (number == words.size() + 1) {
                words.add(new Word(consonants, roots));
            } else if (number == words.size() && number > 0) {
                Word begun = words.removeLast();
                roots.addAll(begun.roots());
                words.add(new Word(begun.consonants() + consonants, roots));
            } else {
                throw new IllegalStateException("the order of the words at " + line);
            }
        });
        return ayahs;
    }

    /**
     * An ayah as one number.
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @return the number
     */
    public static int key(int surah, int ayah) {
        return surah * AYAHS + ayah;
    }

    /**
     * The strong consonants of an Arabic word; «ة» counts as «ت».
     *
     * @param word the word, with its tashkeel
     * @return its consonants
     */
    public static String consonants(String word) {
        StringBuilder kept = new StringBuilder();
        word.chars().map(c -> c == 'ة' ? 'ت' : c).filter(c -> STRONG.indexOf(c) >= 0).forEach(c -> kept.append((char) c));
        return kept.toString();
    }

    /**
     * Whether a part of an ayah's text is a word and not a pause mark or the sajdah sign.
     *
     * @param part the part between two spaces
     * @return {@code true} for a word
     */
    public static boolean isWord(String part) {
        return part.codePoints().anyMatch(c -> Character.getType(c) == Character.OTHER_LETTER);
    }

    /**
     * The strong consonants of a segment of the file, in Arabic; «p» is «ة».
     *
     * @param latin the segment
     * @return its consonants
     */
    private static String fromLatin(String latin) {
        StringBuilder arabic = new StringBuilder();
        latin.chars().map(c -> c == 'p' ? 't' : c).map(LATIN::indexOf).filter(i -> i >= 0)
                .forEach(i -> arabic.append(ARABIC.charAt(i)));
        return consonants(arabic.toString());
    }

    /**
     * A root in Arabic letters.
     *
     * @param root the root, in the letters of the file
     * @return the root as the dictionary writes it
     */
    private static String arabic(String root) {
        StringBuilder arabic = new StringBuilder();
        root.chars().forEach(c -> {
            int i = LATIN.indexOf(c);
            if (i < 0) {
                throw new IllegalStateException("the letters of the root " + root);
            }
            arabic.append(ARABIC.charAt(i));
        });
        return arabic.toString();
    }
}
