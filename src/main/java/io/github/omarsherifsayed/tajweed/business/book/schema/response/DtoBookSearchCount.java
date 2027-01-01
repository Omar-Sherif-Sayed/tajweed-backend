package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * How many texts of a book answer a search.
 *
 * @param book   the book: {@code HISN_ALMUSLIM}, or the code of a book of {@code /v1/books}
 * @param title  its title
 * @param author its author
 * @param count  the texts found in it, whatever book was chosen
 */
@Schema(description = "How many texts of a book answer a search.")
public record DtoBookSearchCount(String book, String title, String author, int count) {
}
