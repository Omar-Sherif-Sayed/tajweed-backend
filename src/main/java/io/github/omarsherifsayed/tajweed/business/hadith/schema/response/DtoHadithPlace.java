package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Where a hadith stands: a book of a collection.
 *
 * @param collection the collection's name ({@code bukhari}), used in the paths
 * @param titleAr    the collection's Arabic title, or {@code null}
 * @param titleEn    the collection's English title, or {@code null}
 * @param book       the book
 */
@Schema(description = "A book of a collection, with the collection's titles.")
public record DtoHadithPlace(String collection, String titleAr, String titleEn, DtoHadithBook book) {
}
