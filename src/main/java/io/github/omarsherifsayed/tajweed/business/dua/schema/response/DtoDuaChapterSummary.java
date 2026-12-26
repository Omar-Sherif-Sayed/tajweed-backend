package io.github.omarsherifsayed.tajweed.business.dua.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A chapter in the list of its book.
 *
 * @param number    its place in the book, from 1
 * @param title     its title as printed
 * @param page      its first page in the printed edition, or {@code null} when its text names none
 * @param itemCount how many numbered duas or points it holds
 */
@Schema(description = "A chapter in the list of its book.")
public record DtoDuaChapterSummary(int number, String title, Integer page, int itemCount) {
}
