package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A book with the list of its chapters.
 *
 * @param source   the book
 * @param chapters its chapters, in order
 * @param names    the Names of Allah it explains, in its numbers; empty for the other books
 */
@Schema(description = "A book with the list of its chapters.")
public record DtoBook(DtoBookSource source, List<DtoBookChapterSummary> chapters, List<DtoNameOfAllah> names) {
}
