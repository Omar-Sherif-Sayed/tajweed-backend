package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The hadith collections stored, in sunnah.com's order, then the books that are not sunnah.com's.
 *
 * @param collections  the collections that have hadiths stored
 * @param commentaries the scholars' commentaries on them, by the years their authors died
 * @param credit       sunnah.com, to be shown
 */
@Schema(description = "sunnah.com's hadith collections and their credit.")
public record DtoHadithCollections(List<DtoHadithCollection> collections, List<DtoHadithCommentary> commentaries,
                                   DtoCredit credit) {
}
