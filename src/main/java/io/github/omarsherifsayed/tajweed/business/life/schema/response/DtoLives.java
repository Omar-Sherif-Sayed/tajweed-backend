package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The Lives.
 *
 * @param parts the parts: the prophets, the Seerah, the Companions, the scholars
 */
@Schema(description = "The Lives, in their parts.")
public record DtoLives(List<DtoLifePart> parts) {
}
