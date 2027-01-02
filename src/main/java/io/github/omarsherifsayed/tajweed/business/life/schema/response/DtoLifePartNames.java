package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A part of the lives, with the name of each.
 *
 * @param part  its name in the address
 * @param lives its lives, in their order
 */
@Schema(description = "A part of the lives, with the name of each.")
public record DtoLifePartNames(String part, List<DtoLifeName> lives) {
}
