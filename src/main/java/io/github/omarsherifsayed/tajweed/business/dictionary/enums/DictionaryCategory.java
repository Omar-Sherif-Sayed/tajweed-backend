package io.github.omarsherifsayed.tajweed.business.dictionary.enums;

/**
 * The kind of a book of the dictionary, as the project its files come from sorts them.
 */
public enum DictionaryCategory {
    /** A dictionary of the language. */
    LANGUAGE,
    /** The rare words of the Quran, of the hadith, or of both. */
    GHARIB,
    /** The terms of the sciences, among them fiqh. */
    TERMS,
    /** Words by subject, and the differences between words that are near in meaning. */
    TOPICS,
    /** The words of everyday speech. */
    COLLOQUIAL
}
