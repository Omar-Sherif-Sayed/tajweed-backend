package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One book («كتاب») of a hadith collection.
 *
 * @param number            sunnah.com's number of it (a text: {@code 1}, {@code -1} for an introduction …)
 * @param nameAr            its Arabic name, or {@code null}
 * @param nameEn            its English name, or {@code null}
 * @param hadithStartNumber the first hadith's number, as sunnah.com gives it, or {@code null}
 * @param hadithEndNumber   the last hadith's number, or {@code null}
 * @param hadithCount       the hadiths stored
 */
@Schema(description = "A book of a hadith collection.")
public record DtoHadithBook(String number, String nameAr, String nameEn, Integer hadithStartNumber,
                            Integer hadithEndNumber, int hadithCount) {
}
