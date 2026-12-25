package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An entry to go to.
 *
 * @param dictionary the book's code
 * @param number     the entry's number in the book
 * @param head       its title
 */
@Schema(description = "An entry to go to: its book, number and title.")
public record DtoDictionaryLink(String dictionary, int number, String head) {
}
