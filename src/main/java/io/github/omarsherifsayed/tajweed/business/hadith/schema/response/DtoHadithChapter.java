package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A chapter of a book of hadith, whole.
 *
 * @param place   the book it is in
 * @param texts   its title and its opening words, Arabic first
 * @param hadiths its hadiths, in the book's order
 */
@Schema(description = "A chapter of a book of hadith, whole.")
public record DtoHadithChapter(DtoHadithPlace place, List<DtoHadithChapterText> texts, List<DtoCollectionHadith> hadiths) {
}
