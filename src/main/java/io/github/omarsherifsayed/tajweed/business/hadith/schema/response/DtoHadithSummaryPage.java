package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One page of a search in HadeethEnc's encyclopedia.
 *
 * @param hadiths the hadiths of the page: those with the words together first, then those with every word
 * @param page    the page, from 0
 * @param size    the page's size
 * @param total   the hadiths found
 * @param credit  HadeethEnc, to be shown
 */
@Schema(description = "One page of a search in the encyclopedia of hadiths.")
public record DtoHadithSummaryPage(List<DtoHadithSummary> hadiths, int page, int size, int total, DtoCredit credit) {
}
