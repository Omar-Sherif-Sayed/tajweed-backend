package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A part of the Lives with its lives.
 *
 * @param part   {@code prophets}, {@code seerah}, {@code companions} or {@code scholars}
 * @param groups its groups in their order: the stages of the Seerah, the groups of Companions, of scholars; empty for the prophets
 * @param lives  its lives in their order: that of Ibn Kathir's chapters, of the events, of the list, of the years of death
 */
@Schema(description = "A part of the Lives.")
public record DtoLifePart(String part, List<DtoLifeGroup> groups, List<DtoLifeSummary> lives) {
}
