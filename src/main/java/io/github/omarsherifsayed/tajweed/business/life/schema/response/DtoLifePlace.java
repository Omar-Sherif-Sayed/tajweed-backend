package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A place of the Quran, without its text.
 *
 * @param surah     the surah
 * @param surahName its Arabic name
 * @param ayahFrom  the first ayah
 * @param ayahTo    the last ayah
 */
@Schema(description = "A place of the Quran.")
public record DtoLifePlace(int surah, String surahName, int ayahFrom, int ayahTo) {
}
