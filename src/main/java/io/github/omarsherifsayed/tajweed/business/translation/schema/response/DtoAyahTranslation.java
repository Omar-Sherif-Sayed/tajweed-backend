package io.github.omarsherifsayed.tajweed.business.translation.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An ayah's translation.
 *
 * @param ayahNumber the ayah's number in its surah
 * @param text       the translation as received — its footnote marks ({@code <sup foot_note=…>}) included
 */
@Schema(description = "An ayah's translation, as received (footnote marks included).")
public record DtoAyahTranslation(int ayahNumber, String text) {
}
