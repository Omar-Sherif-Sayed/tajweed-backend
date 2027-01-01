package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarText;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What a chapter holds: a dua, a numbered point, a paragraph between them or a heading.
 *
 * @param position    its place in the chapter, from 1
 * @param number      the book's own number, or {@code null} for a paragraph or a heading
 * @param heading     whether it is a heading of the book inside the chapter
 * @param page        its page in the printed edition, or {@code null} when its text names none
 * @param body        its text with its footnotes and Quran passages
 * @param repeatCount how many times it is said, or {@code null} when the book gives no single count
 * @param repeatText  the book's own words for that count, quoted from the text
 */
@Schema(description = "A dua, a point, a paragraph or a heading of a chapter.")
public record DtoBookItem(int position, Integer number, boolean heading, Integer page, DtoAdhkarText body,
        Integer repeatCount, String repeatText) {
}
