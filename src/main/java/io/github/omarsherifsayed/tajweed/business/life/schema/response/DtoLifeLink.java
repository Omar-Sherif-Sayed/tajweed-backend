package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A kinship the Quran states.
 *
 * @param life       the code of the first
 * @param lifeName   his name
 * @param linked     the code of the other
 * @param linkedName his name
 * @param kind       what the other is to the first: {@code CHILD} or {@code BROTHER}
 * @param passage    the ayah that states it
 */
@Schema(description = "A kinship the Quran states, with its ayah.")
public record DtoLifeLink(String life, String lifeName, String linked, String linkedName, String kind, DtoTopicPassage passage) {
}
