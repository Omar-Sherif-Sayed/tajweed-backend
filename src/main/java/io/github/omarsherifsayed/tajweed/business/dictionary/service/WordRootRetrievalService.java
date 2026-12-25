package io.github.omarsherifsayed.tajweed.business.dictionary.service;

import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoAyahRoots;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoEntryAyahs;

/**
 * From a word of an ayah to the dictionary, and from an entry of the dictionary to the ayahs.
 */
public interface WordRootRetrievalService {

    /**
     * Whether both the books and the roots are in the database.
     *
     * @return {@code true} when both last imports ended well
     */
    boolean isLoaded();

    /**
     * The words of an ayah whose root is in the dictionary.
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @return the words
     */
    DtoAyahRoots getAyahRoots(int surah, int ayah);

    /**
     * The ayahs that have a word of an entry's roots.
     *
     * @param dictionary the book's code
     * @param number     the entry's number
     * @param page       the page, from 0
     * @param size       ayahs a page
     * @return the ayahs
     */
    DtoEntryAyahs getEntryAyahs(String dictionary, int number, int page, int size);
}
