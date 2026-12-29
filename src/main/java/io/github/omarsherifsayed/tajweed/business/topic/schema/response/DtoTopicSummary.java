package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A subject in the list.
 *
 * @param code     its code, used in the paths
 * @param nameAr   its Arabic name
 * @param stations its stations
 * @param hadiths  the hadiths of its chapters
 * @param passages the passages of the Quran quoted in its chapters
 * @param opening  the passage it opens with, or {@code null}
 */
@Schema(description = "A subject, counted.")
public record DtoTopicSummary(String code, String nameAr, int stations, int hadiths, int passages, DtoTopicPassage opening) {
}
