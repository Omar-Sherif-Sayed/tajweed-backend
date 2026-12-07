package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A hadith of a collection, in every language sunnah.com gives it.
 *
 * @param number     its number in the collection (a text: {@code 1}, {@code 8a} …)
 * @param chapterKey sunnah.com's id of its chapter, or {@code null}
 * @param texts      its texts, Arabic first
 * @param sourceUrl  its page on sunnah.com
 */
@Schema(description = "A hadith of a collection.")
public record DtoCollectionHadith(String number, String chapterKey, List<DtoCollectionHadithText> texts,
                                  String sourceUrl) {
}
