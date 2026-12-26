package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The books of a collection, in the collection's order.
 *
 * @param collection the collection
 * @param books      its books
 * @param credit     whose text it is, to be shown
 */
@Schema(description = "The books of a hadith collection.")
public record DtoHadithBooks(DtoHadithCollection collection, List<DtoHadithBook> books, DtoCredit credit) {
}
