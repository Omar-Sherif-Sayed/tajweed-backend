package io.github.omarsherifsayed.tajweed.business.adhkar.text;

/**
 * A passage's row.
 *
 * @param chapter    its part, or {@code null}
 * @param item       its dhikr, or {@code null}
 * @param occurrence which ﴿ ﴾ of the owner's text
 * @param surah      the surah
 * @param surahName  its Arabic name
 * @param ayahFrom   the first ayah
 * @param ayahTo     the last ayah
 * @param wordFrom   the first word of the first ayah, or {@code null}
 * @param wordTo     the last word of the last ayah, or {@code null}
 */
public record BookPassage(Integer chapter, Integer item, int occurrence, int surah, String surahName, int ayahFrom,
        int ayahTo, Integer wordFrom, Integer wordTo) implements BookOwned {
}
