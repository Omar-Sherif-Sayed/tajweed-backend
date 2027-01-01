package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarText;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One chapter with all it holds.
 *
 * @param number   its place in the book
 * @param title    its title
 * @param part     the part of the book it stands in, or {@code null}
 * @param page     its first page, or {@code null} when its text names none
 * @param intro    its own text when it is prose, or the footnote of its title, or {@code null}
 * @param items    its duas, points, paragraphs and headings, in order
 * @param previous the chapter before, or {@code null}
 * @param next     the chapter after, or {@code null}
 * @param source   the book
 */
@Schema(description = "One chapter with all it holds.")
public record DtoBookChapter(int number, String title, String part, Integer page, DtoAdhkarText intro,
        List<DtoBookItem> items, Integer previous, Integer next, DtoBookSource source) {
}
