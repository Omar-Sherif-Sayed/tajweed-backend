package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A hadith a search found, whole.
 *
 * @param place  its collection and book
 * @param hadith the hadith, with every text and grade
 */
@Schema(description = "A hadith found, whole, with its place.")
public record DtoHadithSearchHit(DtoHadithPlace place, DtoCollectionHadith hadith) {
}
