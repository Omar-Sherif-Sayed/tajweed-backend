package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * How many results a book has.
 *
 * @param dictionary the book's code
 * @param count      its results
 */
@Schema(description = "How many results a book has.")
public record DtoDictionaryCount(String dictionary, int count) {
}
