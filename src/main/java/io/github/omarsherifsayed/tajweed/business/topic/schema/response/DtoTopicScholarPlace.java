package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A chapter of a scholar's book in a station, or some texts of one: by the chapter's title, and the texts by their opening words. It
 * is read whole under {@code /v1/duas/books/{book}/chapters/{number}}.
 *
 * @param book      the book's code
 * @param bookTitle the book's title
 * @param author    its author
 * @param number    the chapter's place in the book
 * @param title     the chapter's title
 * @param itemFrom  the place in the chapter of the first text meant, or {@code null} for the whole chapter
 * @param itemTo    the place of the last one, or {@code null}
 * @param opening   the first words of the first text, or {@code null} for the whole chapter
 */
@Schema(description = "A chapter of a scholar's book, or some texts of one.")
public record DtoTopicScholarPlace(String book, String bookTitle, String author, int number, String title, Integer itemFrom, Integer itemTo,
                                   String opening) {
}
