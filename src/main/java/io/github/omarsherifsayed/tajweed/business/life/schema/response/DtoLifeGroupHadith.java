package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithSearchHit;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A hadith a group opens with.
 *
 * @param group  the group's code
 * @param hadith the hadith, whole
 */
@Schema(description = "A hadith a group opens with.")
public record DtoLifeGroupHadith(String group, DtoHadithSearchHit hadith) {
}
