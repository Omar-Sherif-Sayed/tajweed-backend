package io.github.omarsherifsayed.tajweed.business.translation.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Every kept translation of a surah in the request's language — one per source, in a fixed order that is not a ranking
 * (the web shows them as tabs side by side — the author, 2026-12-18).
 *
 * @param surahNumber  the surah
 * @param translations the translations; empty when the language has none
 */
@Schema(description = "Every kept translation of a surah in the request's language, each with its source.")
public record DtoSurahTranslations(int surahNumber, List<DtoTranslation> translations) {
}
