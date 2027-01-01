package io.github.omarsherifsayed.tajweed.business.cause.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Why an ayah was revealed, as the scholars' books report it.
 *
 * @param books the books that speak of it, in order; empty when none does
 */
@Schema(description = "Why an ayah was revealed, as the scholars' books report it.")
public record DtoAyahCauses(List<DtoCauseBook> books) {
}
