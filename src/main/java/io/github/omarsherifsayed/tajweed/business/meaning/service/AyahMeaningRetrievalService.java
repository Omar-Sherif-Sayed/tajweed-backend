package io.github.omarsherifsayed.tajweed.business.meaning.service;

import io.github.omarsherifsayed.tajweed.business.meaning.schema.response.DtoAyahMeanings;

/**
 * The meanings of an ayah's difficult words.
 */
public interface AyahMeaningRetrievalService {

    /**
     * Whether both books are in the database.
     *
     * @return {@code true} when both were read well last time
     */
    boolean isLoaded();

    /**
     * What each book says of an ayah's words.
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @return the books that explain a word of it
     */
    DtoAyahMeanings getAyahMeanings(int surah, int ayah);
}
