package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A part of the book in its list.
 *
 * @param number    -1 the preface, 0 «فضل الذكر», 1 – 132 the chapters
 * @param title     its title as printed
 * @param page      its first page in the official PDF
 * @param itemCount how many adhkar it holds
 */
@Schema(description = "A part of Hisn al-Muslim in its list.")
public record DtoAdhkarChapterSummary(int number, String title, int page, int itemCount) {
}
