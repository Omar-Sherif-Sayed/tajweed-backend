package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A group of subjects.
 *
 * @param code   its code
 * @param nameAr its Arabic name
 * @param topics its subjects
 */
@Schema(description = "A group of subjects.")
public record DtoTopicGroup(String code, String nameAr, List<DtoTopicSummary> topics) {
}
