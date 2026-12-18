package io.github.omarsherifsayed.tajweed.business.translation.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One translation of a surah, with its source.
 *
 * @param source where it comes from
 * @param ayahs  every ayah of the surah, in order
 */
@Schema(description = "One translation of a surah, with its source.")
public record DtoTranslation(DtoTranslationSource source, List<DtoAyahTranslation> ayahs) {
}
