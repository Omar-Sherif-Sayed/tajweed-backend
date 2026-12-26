package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The hadiths that list the Names of Allah.
 *
 * @param lists  one for each hadith stored
 * @param credit sunnah.com, to be shown
 */
@Schema(description = "The hadiths that list the Names of Allah.")
public record DtoHadithNameLists(List<DtoHadithNameList> lists, DtoCredit credit) {
}
