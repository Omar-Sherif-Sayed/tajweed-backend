package io.github.omarsherifsayed.tajweed.business.translation.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Where a translation comes from — shown with every text of it (the author, 2026-12-01: every text with its source;
 * 2026-12-18: a translation kept from two sources is shown from both, each with its own).
 *
 * @param id           our id of the translation
 * @param provider     {@code QURANENC} or {@code QURAN_FOUNDATION}
 * @param providerName the source as credited: «QuranEnc.com» or «Quran Foundation»
 * @param providerUrl  the source's site
 * @param name         its name, as the source gives it
 * @param translator   the translator, as the source describes it
 * @param language     the interface language it serves
 * @param version      its version, as QuranEnc lists it, or {@code null}
 * @param updatedAt    when QuranEnc last updated it, or {@code null}
 * @param quranEncUrl  its page on QuranEnc (for the Quran Foundation's: the page that reviewed it), or {@code null}
 */
@Schema(description = "A translation's source: who it is kept from, its name, translator, version and QuranEnc page.")
public record DtoTranslationSource(int id, String provider, String providerName, String providerUrl, String name,
                                   String translator, String language, String version, Instant updatedAt,
                                   String quranEncUrl) {
}
