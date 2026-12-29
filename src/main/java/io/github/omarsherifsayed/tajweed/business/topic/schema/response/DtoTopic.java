package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A subject: its path, its books, and where its explanation names it in the mushaf.
 *
 * @param topic       the subject
 * @param groupNameAr the Arabic name of its group
 * @param stations    its path
 * @param books       its books, the two Sahihs first
 * @param tafsirName  the book of explanation that names it, or {@code null}
 * @param surahs      the surahs whose explanation names it
 * @param links       the subjects linked to it
 */
@Schema(description = "A subject whole.")
public record DtoTopic(DtoTopicSummary topic, String groupNameAr, List<DtoTopicStationSummary> stations,
        List<DtoTopicBook> books, String tafsirName, List<DtoTopicSurah> surahs, List<DtoTopicSummary> links) {
}
