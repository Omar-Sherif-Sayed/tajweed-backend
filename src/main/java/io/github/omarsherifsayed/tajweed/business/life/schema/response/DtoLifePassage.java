package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A passage of the Quran, with its explanation.
 *
 * @param tafsirName the book of explanation, or {@code null} when it was not fetched yet
 * @param passage    the passage
 * @param credit     where the explanation is from
 */
@Schema(description = "A passage of the Quran, with its explanation.")
public record DtoLifePassage(String tafsirName, DtoTopicPassage passage, DtoCredit credit) {
}
