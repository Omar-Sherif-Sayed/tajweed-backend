package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One ayah, or the quoted part of it, from the Tanzil text the application ships — never typed.
 *
 * @param number    the ayah's number in its surah
 * @param text      its words, cut to the quoted ones when the book quotes part of it
 * @param fromStart whether the words begin at the ayah's start
 * @param toEnd     whether they reach its end (where its number is shown)
 */
@Schema(description = "An ayah, or the quoted part of it, from the Tanzil text.")
public record DtoAdhkarAyah(int number, String text, boolean fromStart, boolean toEnd) {
}
