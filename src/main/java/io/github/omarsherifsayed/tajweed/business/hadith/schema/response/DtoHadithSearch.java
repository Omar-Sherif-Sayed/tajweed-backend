package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One page of a search in sunnah.com's collections.
 *
 * @param hits   the hadiths of the page: those with the words together first, then those with every word
 * @param books  the books whose name answers the search, on the first page only
 * @param counts the hadiths found in each collection, whatever collection was chosen
 * @param page   the page, from 0
 * @param size   the page's size
 * @param total  the hadiths found in what was searched
 * @param credit sunnah.com, to be shown
 */
@Schema(description = "One page of a search in the hadith collections.")
public record DtoHadithSearch(List<DtoHadithSearchHit> hits, List<DtoHadithPlace> books,
                              List<DtoHadithSearchCount> counts, int page, int size, int total, DtoCredit credit) {
}
