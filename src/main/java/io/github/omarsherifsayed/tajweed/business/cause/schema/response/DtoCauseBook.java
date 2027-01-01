package io.github.omarsherifsayed.tajweed.business.cause.schema.response;

import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSource;
import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoBookText;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * What one book reports of an ayah's revelation. The chapter is read whole under {@code /v1/books/{book}/chapters/{chapter}}.
 *
 * @param source       the book
 * @param chapter      the place of its chapter on the surah
 * @param chapterTitle the chapter's title
 * @param texts        its texts about the ayah, each whole, in the book's order
 */
@Schema(description = "What one book reports of an ayah's revelation.")
public record DtoCauseBook(DtoBookSource source, int chapter, String chapterTitle, List<DtoBookText> texts) {
}
