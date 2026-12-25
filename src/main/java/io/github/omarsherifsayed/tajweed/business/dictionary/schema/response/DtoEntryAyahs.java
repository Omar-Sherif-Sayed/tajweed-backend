package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.github.omarsherifsayed.tajweed.business.quran.schema.response.DtoSearchHit;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoContentSource;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The ayahs that have a word of an entry's roots.
 *
 * @param total      how many ayahs
 * @param words      how many words in them
 * @param page       the page given, from 0
 * @param size       ayahs a page
 * @param ayahs      the page's ayahs, in the order of the mushaf, each with the places of the words
 * @param textSource the source of the ayahs' text
 * @param credit     the source of the roots, to be named with its link wherever they are used
 */
@Schema(description = "The ayahs that have a word of an entry's roots, with the words to highlight.")
public record DtoEntryAyahs(int total, int words, int page, int size, List<DtoSearchHit> ayahs,
                            DtoContentSource textSource, DtoCredit credit) {
}
