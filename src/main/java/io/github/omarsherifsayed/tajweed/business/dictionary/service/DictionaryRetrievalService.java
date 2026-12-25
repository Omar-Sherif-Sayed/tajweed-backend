package io.github.omarsherifsayed.tajweed.business.dictionary.service;

import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaries;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryEntry;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryRoots;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionarySearch;
import java.util.List;

/**
 * Searches the dictionary and reads its entries (F52). The texts are answered as the books have them.
 */
public interface DictionaryRetrievalService {

    /**
     * Whether every book has been read: before that, or while they are read again, an answer may change at any moment.
     *
     * @return {@code true} when the last import ended well
     */
    boolean isLoaded();

    /**
     * The books.
     *
     * @return the books and the project their files come from
     */
    DtoDictionaries getDictionaries();

    /**
     * Searches the books: a root, then the entries' titles, then inside the texts.
     *
     * @param q            a root, a word or a sentence, with or without tashkeel
     * @param dictionaries the codes of the chosen books; empty for all
     * @param page         the page, from 0
     * @param size         results a page
     * @return the results; {@code INVALID_REQUEST} when nothing typed is an Arabic letter
     */
    DtoDictionarySearch search(String q, List<String> dictionaries, int page, int size);

    /**
     * One entry, whole.
     *
     * @param dictionary the book's code
     * @param number     the entry's number
     * @param q          the search it was opened from, to mark its places, or {@code null}
     * @return the entry; {@code NOT_FOUND_DICTIONARY_ENTRY} when there is none
     */
    DtoDictionaryEntry getEntry(String dictionary, int number, String q);

    /**
     * The roots of a letter.
     *
     * @param letter     the first letter
     * @param dictionary the code of one book, or {@code null} for all
     * @return the roots
     */
    DtoDictionaryRoots getRoots(String letter, String dictionary);
}
