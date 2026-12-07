package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The virtues the book states, in order.
 *
 * @param virtues the virtues
 * @param source  the book and its sources
 */
@Schema(description = "The virtues stated by Hisn al-Muslim.")
public record DtoAdhkarVirtues(List<DtoAdhkarVirtue> virtues, DtoAdhkarSource source) {
}
