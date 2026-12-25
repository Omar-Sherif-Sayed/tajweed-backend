package io.github.omarsherifsayed.tajweed.business.reciter.service;

import io.github.omarsherifsayed.tajweed.business.reciter.schema.response.DtoSurahWaveform;

/**
 * Gives the loudness of a surah file, reading the file the first time it is asked for.
 */
public interface SurahWaveformService {

    /**
     * The loudness of one surah of a recitation.
     *
     * @param recitationId the recitation
     * @param surahNumber  the surah, 1 to 114 (checked by the controller)
     * @return the values, or whether to ask again
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_RECITATION}
     */
    DtoSurahWaveform getWaveform(int recitationId, int surahNumber);
}
