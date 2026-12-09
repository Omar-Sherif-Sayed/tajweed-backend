package io.github.omarsherifsayed.tajweed.business.quran.search;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Tells whether a text holds words of the Quran that are not marked as Quran — {@value #RUN} words or more in a row
 * that stand, in the same order, inside one ayah.
 *
 * <p>Why: a client may show a text without its tashkeel (a display layer), but never a word of the Quran (the author,
 * 2026-12-09: «لو في شيء مش متأكد فيه تشكل أو لا سيبه بالتشكيل»). A book of adhkar marks its Quran passages between
 * ﴿ ﴾, yet many adhkar are said in the Quran's own words without that mark — «لا إله إلا أنت سبحانك إني كنت من
 * الظالمين», «حسبنا الله ونعم الوكيل». A text this class flags keeps its tashkeel. It answers «these words are also
 * in the Quran», never «this is a quotation» — that would need a scholar — so it flags generously: {@value #RUN}
 * words, letters compared without their marks by {@link ArabicSearchNormalizer}, punctuation ignored.
 *
 * <p>What is inside ﴿ ﴾, ( ) or { } is not looked at: the clients keep the tashkeel there in every case, and the
 * passages between ﴿ ﴾ are shown from the Tanzil text. Footnote marks written {@code ⟦page:marker⟧} are ignored.
 */
public final class QuranWording {

    /** How many words in a row make a text «hold words of the Quran» (four: «حسبنا الله ونعم الوكيل»). */
    public static final int RUN = 4;

    /** A footnote mark of a book, {@code ⟦page:marker⟧}. */
    private static final Pattern MARK = Pattern.compile("⟦[^⟧]*⟧");

    /** Everything but the Arabic letters (after the normaliser: marks, digits, punctuation). */
    private static final Pattern NOT_LETTER = Pattern.compile("[^\\u0621-\\u064A]");

    /** Every run of {@value #RUN} words of every ayah, tidied, the words joined by one space. */
    private final Set<String> runs = new HashSet<>();

    /**
     * Builds the set of runs.
     *
     * @param simpleClean the «Simple (Clean)» search text of every ayah
     */
    public QuranWording(List<String> simpleClean) {
        for (String ayah : simpleClean) {
            List<String> words = words(ayah);
            for (int i = 0; i + RUN <= words.size(); i++) {
                runs.add(String.join(" ", words.subList(i, i + RUN)));
            }
        }
    }

    /**
     * Whether a text holds {@value #RUN} words in a row of one ayah outside ﴿ ﴾, ( ) and { }.
     *
     * @param text the text, as stored
     * @return {@code true} when it does — a client then keeps its tashkeel
     */
    public boolean holds(String text) {
        if (text == null) {
            return false;
        }
        List<String> words = words(outsideBrackets(MARK.matcher(text).replaceAll(" ")));
        for (int i = 0; i + RUN <= words.size(); i++) {
            if (runs.contains(String.join(" ", words.subList(i, i + RUN)))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The tidied words of a text: marks and punctuation removed, the letters folded, empty pieces dropped.
     *
     * @param text the text
     * @return its words
     */
    private static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        for (String w : ArabicSearchNormalizer.normalize(text, false).split(" ")) {
            String letters = NOT_LETTER.matcher(w).replaceAll("");
            if (!letters.isEmpty()) {
                out.add(letters);
            }
        }
        return out;
    }

    /**
     * The text with everything inside ﴿ ﴾, ( ) and { } replaced by a space (nesting counted).
     *
     * @param text the text
     * @return the rest
     */
    private static String outsideBrackets(String text) {
        StringBuilder out = new StringBuilder(text.length());
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '﴿' || c == '(' || c == '{') {
                depth++;
                out.append(' ');
            } else if (c == '﴾' || c == ')' || c == '}') {
                depth = Math.max(0, depth - 1);
                out.append(' ');
            } else {
                out.append(depth > 0 ? ' ' : c);
            }
        }
        return out.toString();
    }
}
