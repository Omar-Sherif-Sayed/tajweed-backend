package io.github.omarsherifsayed.tajweed.business.hadith.search;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A hadith's text as it is searched — the same rules for the text and for what is typed; the text shown is never
 * changed.
 *
 * <p>The rules: the markup is left out; vowel marks, the small alef, the tatweel and Latin accents do not count;
 * أ إ آ ٱ are ا, ؤ is و, ئ and ى are ي, ة is ه; the letters are lower case; an apostrophe is left out («Aa'isha» is
 * «aaisha»); every other sign is a space. The Arabic letters are kept in the 1-byte range of a Java string, so the
 * 45,000 hadiths take half the memory.
 */
public final class HadithWords {

    /** The text holds the words together, as whole words (a joined و, ب, ال … does not count). */
    public static final int TOGETHER = 0;

    /** The text holds every word, somewhere. */
    public static final int EVERY_WORD = 1;

    /** The text lacks a word. */
    public static final int NONE = -1;

    /** An HTML tag, an HTML entity, or sunnah.com's {@code [quran]} tag. */
    private static final Pattern MARKUP = Pattern.compile("<[^>]*>|&[#a-zA-Z0-9]{1,8};|\\[/?quran[^\\]]*\\]");

    /** The first and the last Arabic letter (hamza … ya). */
    private static final char FIRST_ARABIC = '\u0621';

    /** The last Arabic letter. */
    private static final char LAST_ARABIC = '\u064a';

    /** What is taken from an Arabic letter's code, to bring it into the 1-byte range (as ISO 8859-6 does). */
    private static final int ARABIC_SHIFT = 0x0560;

    /** The signs written inside a Latin word for a hamza, an ayn or a genitive. */
    private static final String APOSTROPHES = "'\u2019\u2018\u0060\u00b4\u02bf\u02be\u02bc\u02bb";

    /** What may stand joined before an Arabic word: و, ف, ب, ك, ل and the article. */
    private static final Set<String> PREFIXES = Stream.of("و", "ف", "ب", "ك", "ل", "ال", "وال", "فال", "بال", "كال", "لل",
            "ولل", "فلل", "وب", "ول", "فب", "فل", "وبال").map(HadithWords::letters).collect(Collectors.toUnmodifiableSet());

    /**
     * Not instantiated: static methods only.
     */
    private HadithWords() {
    }

    /**
     * A text ready to be searched: its words with one space between them, and a space at each end.
     *
     * @param text the text, with or without markup
     * @return the words
     */
    public static String plain(String text) {
        return " " + letters(MARKUP.matcher(text).replaceAll(" ")) + " ";
    }

    /**
     * The words typed.
     *
     * @param query what the visitor typed
     * @return the words, tidied as {@link #plain}; none when it holds no letter and no digit
     */
    public static List<String> words(String query) {
        String tidy = plain(query).strip();
        return tidy.isEmpty() ? List.of() : List.of(tidy.split(" "));
    }

    /**
     * Whether a tidied word or sentence is written in Arabic letters.
     *
     * @param tidy the text, as {@link #plain} gives it
     * @return {@code true} when it holds one
     */
    public static boolean isArabic(String tidy) {
        return tidy.chars().anyMatch(c -> c >= FIRST_ARABIC - ARABIC_SHIFT && c <= LAST_ARABIC - ARABIC_SHIFT);
    }

    /**
     * How well a text answers a search.
     *
     * @param plain the text, as {@link #plain} gives it
     * @param words the words typed, as {@link #words} gives them
     * @return {@link #TOGETHER}, {@link #EVERY_WORD} or {@link #NONE}
     */
    public static int match(String plain, List<String> words) {
        for (String word : words) {
            if (!plain.contains(word)) {
                return NONE;
            }
        }
        String phrase = String.join(" ", words) + " ";
        for (int i = plain.indexOf(phrase); i >= 0; i = plain.indexOf(phrase, i + 1)) {
            int start = plain.lastIndexOf(' ', i - 1) + 1;
            if (start == i || PREFIXES.contains(plain.substring(start, i))) {
                return TOGETHER;
            }
        }
        return EVERY_WORD;
    }

    /**
     * The letters and digits of a text, tidied, with one space for every run of other signs.
     *
     * @param text the text, without markup
     * @return the tidied text
     */
    private static String letters(String text) {
        String parts = Normalizer.normalize(text, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(parts.length());
        boolean space = false;
        for (int i = 0; i < parts.length(); i++) {
            char c = parts.charAt(i);
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK || type == Character.FORMAT || c == '\u0640' || APOSTROPHES.indexOf(c) >= 0) {
                continue;
            }
            boolean counts = Character.isLetterOrDigit(c) || type == Character.COMBINING_SPACING_MARK
                    || Character.isSurrogate(c);
            if (!counts) {
                space = !out.isEmpty();
                continue;
            }
            if (space) {
                out.append(' ');
                space = false;
            }
            out.append(fold(c));
        }
        return out.toString();
    }

    /**
     * The character a character is searched as.
     *
     * @param c a letter or a digit
     * @return its plain form; an Arabic letter in the 1-byte range, a digit as 0 – 9
     */
    private static char fold(char c) {
        if (Character.isDigit(c)) {
            return (char) ('0' + Character.digit(c, 10));
        }
        char plain = switch (c) {
            case 'ٱ' -> 'ا';
            case 'ى', 'ی' -> 'ي';
            case 'ة' -> 'ه';
            case 'ک' -> 'ك';
            default -> c;
        };
        return plain >= FIRST_ARABIC && plain <= LAST_ARABIC ? (char) (plain - ARABIC_SHIFT) : plain;
    }
}
