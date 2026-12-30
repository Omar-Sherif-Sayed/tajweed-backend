package io.github.omarsherifsayed.tajweed.business.topic.text;

/**
 * The first words of a book's text, shown under a title so that the visitor knows what it opens.
 */
public final class OpeningWords {

    /** The most letters shown. */
    private static final int LONGEST = 260;

    /** Not made. */
    private OpeningWords() {
    }

    /**
     * The first words of a text, none of them cut.
     *
     * @param text the text
     * @return its words up to {@value #LONGEST} letters, on one line
     */
    public static String of(String text) {
        String line = text.strip().replaceAll("\\s+", " ");
        return line.length() <= LONGEST ? line : line.substring(0, Math.max(line.lastIndexOf(' ', LONGEST), 0));
    }
}
