package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * How many hadiths of a collection a search found.
 *
 * @param collection the collection's name
 * @param count      the hadiths found in it
 */
@Schema(description = "How many hadiths of a collection a search found.")
public record DtoHadithSearchCount(String collection, int count) {
}
