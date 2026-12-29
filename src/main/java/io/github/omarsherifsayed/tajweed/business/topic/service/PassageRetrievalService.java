package io.github.omarsherifsayed.tajweed.business.topic.service;

import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;

/**
 * Reads passages of the Quran for the pages that gather them: the topics and the Lives.
 */
public interface PassageRetrievalService {

    /** «التفسير الميسر» among the Quran Foundation's tafsirs: the explanation given beside a passage. */
    int MUYASSAR = 16;

    /**
     * A passage from the Tanzil text; the basmala stored before a surah's first ayah is not part of the ayah.
     *
     * @param surah     the surah
     * @param from      the first ayah
     * @param to        the last ayah
     * @param explained whether its explanation is asked for
     * @return the passage
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_AYAH}
     */
    DtoTopicPassage getPassage(int surah, int from, int to, boolean explained);

    /**
     * The name of the book of explanation.
     *
     * @return its Arabic name, or {@code null} when it was not fetched yet
     */
    String getTafsirName();
}
