package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The explanations of a hadith, each book apart.
 *
 * @param explanations the short one of HadeethEnc first, then the commentaries by the years their authors died
 */
@Schema(description = "The explanations of a hadith, each book apart.")
public record DtoHadithExplanations(List<DtoHadithExplanation> explanations) {
}
