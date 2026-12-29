package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The date of an event in the words of a book. Two books may differ: each is given with its author.
 *
 * @param book   the book's code
 * @param author its author
 * @param words  the words, as the book has them
 */
@Schema(description = "A date in the words of a book.")
public record DtoLifeDate(String book, String author, String words) {
}
