package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One page of the ayahs whose explanation names a subject.
 *
 * @param tafsirName the book of explanation that names it
 * @param passages   the passages, in the order of the mushaf
 * @param page       the page, from 0
 * @param size       the page's size
 * @param total      the passages in all
 * @param credit     whose copy of the book it is
 */
@Schema(description = "The ayahs whose explanation names a subject.")
public record DtoTopicPassagePage(String tafsirName, List<DtoTopicPassage> passages, int page, int size, int total, DtoCredit credit) {
}
