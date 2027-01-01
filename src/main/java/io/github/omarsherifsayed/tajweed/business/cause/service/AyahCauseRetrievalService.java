package io.github.omarsherifsayed.tajweed.business.cause.service;

import io.github.omarsherifsayed.tajweed.business.cause.schema.response.DtoAyahCauses;

/**
 * Why an ayah was revealed.
 */
public interface AyahCauseRetrievalService {

    /**
     * What each book reports of an ayah's revelation.
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @return the books that speak of it
     */
    DtoAyahCauses getAyahCauses(int surah, int ayah);
}
