package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * How many adhkar of a book answer a search.
 *
 * @param book   the book: {@code HISN_ALMUSLIM}, or the code of a book of {@code /v1/duas/books}
 * @param title  its title
 * @param author its author
 * @param count  the adhkar found in it, whatever book was chosen
 */
@Schema(description = "How many adhkar of a book answer a search.")
public record DtoAdhkarBookCount(String book, String title, String author, int count) {
}
