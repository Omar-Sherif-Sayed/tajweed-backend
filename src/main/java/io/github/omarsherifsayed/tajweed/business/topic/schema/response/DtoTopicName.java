package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A subject, by its name alone.
 *
 * @param code   its code
 * @param nameAr its Arabic name
 */
@Schema(description = "A subject, by its name.")
public record DtoTopicName(String code, String nameAr) {
}
