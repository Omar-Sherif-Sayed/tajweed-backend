package io.github.omarsherifsayed.tajweed.business.topic.service;

import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopic;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicName;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassagePage;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicStation;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopics;
import java.util.List;

/**
 * Reads the topics. Only a subject that is {@code REVIEWED} and has a station is given.
 */
public interface TopicRetrievalService {

    /**
     * The groups with their subjects.
     *
     * @return the groups that have a subject to show
     */
    DtoTopics getTopics();

    /**
     * Every subject shown, by its name alone.
     *
     * @return the names, in the order of the groups
     */
    List<DtoTopicName> getNames();

    /**
     * A subject.
     *
     * @param code its code
     * @return its path, its books and its surahs
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_TOPIC}
     */
    DtoTopic getTopic(String code);

    /**
     * A station whole.
     *
     * @param code     the subject's code
     * @param position the station's place, from 1
     * @return its ayahs and its chapters
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_TOPIC}
     */
    DtoTopicStation getStation(String code, int position);

    /**
     * One page of the ayahs whose explanation names a subject.
     *
     * @param code  the subject's code
     * @param surah one surah, or {@code null} for all
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the page
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_TOPIC}
     */
    DtoTopicPassagePage getAyahs(String code, Integer surah, int page, int size);
}
