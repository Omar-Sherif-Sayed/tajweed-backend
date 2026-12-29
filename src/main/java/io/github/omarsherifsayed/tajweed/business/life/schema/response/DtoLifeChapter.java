package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A chapter of a scholar's book in a life. It is read whole under {@code /v1/duas/books/{book}/chapters/{number}}.
 *
 * @param book      the book's code
 * @param bookTitle the book's title
 * @param author    its author
 * @param number    the chapter's place in the book
 * @param title     the chapter's title
 * @param opening   the words the chapter begins with
 * @param words     how many words it has
 */
@Schema(description = "A chapter of a scholar's book, by its title and its opening words.")
public record DtoLifeChapter(String book, String bookTitle, String author, int number, String title, String opening, int words) {
}
