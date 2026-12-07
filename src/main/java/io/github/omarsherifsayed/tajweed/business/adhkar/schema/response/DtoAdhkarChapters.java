package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The parts of the book, in its order.
 *
 * @param chapters the parts
 * @param source   the book and its sources
 */
@Schema(description = "The parts of Hisn al-Muslim.")
public record DtoAdhkarChapters(List<DtoAdhkarChapterSummary> chapters, DtoAdhkarSource source) {
}
