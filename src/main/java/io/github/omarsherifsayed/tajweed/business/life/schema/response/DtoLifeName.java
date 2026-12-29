package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A life, by its name alone.
 *
 * @param code   its code
 * @param nameAr its Arabic name
 */
@Schema(description = "A life, by its name.")
public record DtoLifeName(String code, String nameAr) {
}
