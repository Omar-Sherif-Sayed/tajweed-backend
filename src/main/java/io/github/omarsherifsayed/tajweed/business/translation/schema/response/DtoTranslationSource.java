package io.github.omarsherifsayed.tajweed.business.translation.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Where a translation comes from — shown with every text of it (the author, 2026-12-01: every text with its source).
 *
 * @param id          the Quran Foundation's resource id
 * @param name        its name, as the Quran Foundation gives it
 * @param translator  the translator
 * @param language    the interface language it serves
 * @param quranEncUrl its page on QuranEnc, which reviews it, or {@code null} when QuranEnc does not list it
 * @param provider    who it is kept from: «Quran Foundation»
 * @param providerUrl the provider's site
 */
@Schema(description = "A translation's source: its name, translator, QuranEnc page and provider.")
public record DtoTranslationSource(int id, String name, String translator, String language, String quranEncUrl,
                                  String provider, String providerUrl) {
}
