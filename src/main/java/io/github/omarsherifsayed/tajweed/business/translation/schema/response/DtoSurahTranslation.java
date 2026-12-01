package io.github.omarsherifsayed.tajweed.business.translation.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A surah's translation in the request's language.
 *
 * @param surahNumber the surah
 * @param source      the translation's source, or {@code null} when none is chosen or kept for that language — then
 *                    the client shows the Arabic with a note (AGENTS.md §6.10)
 * @param ayahs       the ayahs' translations, in order (empty without a source)
 */
@Schema(description = "A surah's translation of the meanings in the request's language, with its source.")
public record DtoSurahTranslation(int surahNumber, DtoTranslationSource source, List<DtoAyahTranslation> ayahs) {
}
