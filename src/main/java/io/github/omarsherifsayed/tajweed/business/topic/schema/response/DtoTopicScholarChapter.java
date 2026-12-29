package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A chapter of a scholar's book in a station, by its title alone: it is read whole under
 * {@code /v1/duas/books/{book}/chapters/{number}}.
 *
 * @param book      the book's code
 * @param bookTitle the book's title
 * @param author    its author
 * @param number    the chapter's place in the book
 * @param title     the chapter's title
 */
@Schema(description = "A chapter of a scholar's book, by its title.")
public record DtoTopicScholarChapter(String book, String bookTitle, String author, int number, String title) {
}
