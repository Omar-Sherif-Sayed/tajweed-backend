package io.github.omarsherifsayed.tajweed.business.translation.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An ayah's translation, as received.
 *
 * @param ayahNumber the ayah's number in its surah
 * @param text       the translation as received, its footnote marks included; empty when the source has none for
 *                   this ayah
 * @param footnotes  the translator's notes behind the marks, as received (QuranEnc), or {@code null}
 */
@Schema(description = "An ayah's translation, as received (footnote marks included), with its footnotes if any.")
public record DtoAyahTranslation(int ayahNumber, String text, String footnotes) {
}
