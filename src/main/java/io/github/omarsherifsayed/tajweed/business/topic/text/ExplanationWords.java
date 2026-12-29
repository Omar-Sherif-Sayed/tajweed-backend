package io.github.omarsherifsayed.tajweed.business.topic.text;

import java.util.regex.Pattern;

/**
 * The words of an explanation, for finding a subject in it and for telling two copies of one text: read only, never shown.
 */
public final class ExplanationWords {

    /** The tags of a stored text. */
    private static final Pattern TAG = Pattern.compile("<[^>]*>");

    /** The marks above and below the letters, the lengthening line and the direction marks. */
    private static final Pattern MARKS = Pattern.compile("[\\u064B-\\u065F\\u0670\\u0640\\u06D6-\\u06ED\\u200E\\u200F]");

    /** The forms of alif. */
    private static final Pattern ALIF = Pattern.compile("[أإآٱ]");

    /** What is not a letter. */
    private static final Pattern NOT_LETTER = Pattern.compile("\\P{L}+");

    /**
     * Not instantiated: static methods only.
     */
    private ExplanationWords() {
    }

    /**
     * A text without tags and marks, with one form of alif.
     *
     * @param html the stored text
     * @return its plain words, with their punctuation
     */
    public static String plain(String html) {
        return ALIF.matcher(MARKS.matcher(TAG.matcher(html).replaceAll("")).replaceAll("")).replaceAll("ا");
    }

    /**
     * The letters of a text alone, to compare two copies of it.
     *
     * @param html the stored text
     * @return its letters
     */
    public static String letters(String html) {
        return NOT_LETTER.matcher(plain(html)).replaceAll("");
    }
}
