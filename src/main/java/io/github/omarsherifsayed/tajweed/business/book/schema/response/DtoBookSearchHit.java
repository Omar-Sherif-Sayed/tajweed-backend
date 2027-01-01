package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoBookText;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A dhikr, a hadith or a paragraph found, whole.
 *
 * @param book         the book, as in {@link DtoBookSearchCount}
 * @param chapter      its chapter's place in the book
 * @param chapterTitle its chapter's title
 * @param number       the book's own number, or {@code null} for a paragraph without one
 * @param page         its page in the printed edition, or {@code null}
 * @param body         its text with its footnotes and Quran passages
 */
@Schema(description = "A dhikr, a hadith or a paragraph found, whole.")
public record DtoBookSearchHit(String book, int chapter, String chapterTitle, Integer number, Integer page,
        DtoBookText body) {
}
