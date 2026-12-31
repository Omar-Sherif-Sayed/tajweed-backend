package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A hadith of a collection, in every language it is stored in.
 *
 * @param number     its number in the collection (a text: {@code 1}, {@code 8a} …), or {@code null} when it has none
 * @param chapterKey the id of its chapter, or {@code null}
 * @param texts      its texts, Arabic first
 * @param sourceUrl  its page on sunnah.com, or its book's page when the book is not sunnah.com's
 * @param page       its page in the printed edition, or {@code null}
 * @param explained  the key its explanations are asked for with ({@code /v1/hadith-collections/explanations/{key}}), or {@code null}
 *                   when no book here explains it
 */
@Schema(description = "A hadith of a collection.")
public record DtoCollectionHadith(String number, String chapterKey, List<DtoCollectionHadithText> texts,
                                  String sourceUrl, Integer page, Integer explained) {
}
