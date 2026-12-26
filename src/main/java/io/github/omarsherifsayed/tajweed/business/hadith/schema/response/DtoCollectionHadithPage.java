package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One page of the hadiths of a book, in the collection's order.
 *
 * @param collection the collection
 * @param book       the book
 * @param hadiths    the hadiths of the page
 * @param page       the page, from 0
 * @param size       the page's size
 * @param total      the hadiths of the book
 * @param credit     whose text it is, to be shown
 */
@Schema(description = "One page of the hadiths of a book of a collection.")
public record DtoCollectionHadithPage(DtoHadithCollection collection, DtoHadithBook book,
                                      List<DtoCollectionHadith> hadiths, int page, int size, int total,
                                      DtoCredit credit) {
}
