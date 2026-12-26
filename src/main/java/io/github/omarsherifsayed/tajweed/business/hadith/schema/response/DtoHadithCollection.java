package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A hadith collection: one of sunnah.com's, as the sync stored it, or a book of its own edition ({@code edition}).
 *
 * @param name         its name ({@code bukhari}, {@code muwatta-yahya}), used in the paths
 * @param titleAr      its Arabic title, or {@code null}
 * @param titleEn      its English title, or {@code null}
 * @param shortIntroEn sunnah.com's short English introduction (HTML as received), or {@code null}
 * @param hasChapters  whether its books have chapters
 * @param hadithCount  the hadiths stored
 * @param totalHadith  the hadiths sunnah.com says the collection has, or {@code null}
 * @param edition      its edition when it is not sunnah.com's, or {@code null}
 */
@Schema(description = "A hadith collection of sunnah.com, or a book of its own edition.")
public record DtoHadithCollection(String name, String titleAr, String titleEn, String shortIntroEn, boolean hasChapters,
                                  int hadithCount, Integer totalHadith, DtoHadithEdition edition) {
}
