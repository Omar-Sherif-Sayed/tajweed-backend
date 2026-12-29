package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The groups that have a subject to show.
 *
 * @param groups the groups
 */
@Schema(description = "The groups that have a subject to show.")
public record DtoTopics(List<DtoTopicGroup> groups) {
}
