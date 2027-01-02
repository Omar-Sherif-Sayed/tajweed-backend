package io.github.omarsherifsayed.tajweed.business.reciter.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A reciter, by his name alone.
 *
 * @param id     his id
 * @param nameAr his Arabic name
 * @param nameEn his name in Latin letters
 */
@Schema(description = "A reciter, by his name.")
public record DtoReciterName(int id, String nameAr, String nameEn) {
}
