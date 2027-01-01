package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A chapter in the list of its book.
 *
 * @param number    its place in the book, from 1
 * @param title     its title as printed
 * @param part      the part of the book it stands in, or {@code null} when the book has none there
 * @param page      its first page in the printed edition, or {@code null} when its text names none
 * @param itemCount how many numbered duas or points it holds
 */
@Schema(description = "A chapter in the list of its book.")
public record DtoBookChapterSummary(int number, String title, String part, Integer page, int itemCount) {
}
