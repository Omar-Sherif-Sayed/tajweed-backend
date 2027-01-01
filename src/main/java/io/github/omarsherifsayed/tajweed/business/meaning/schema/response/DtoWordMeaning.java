package io.github.omarsherifsayed.tajweed.business.meaning.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A word or phrase of an ayah and its meaning, both exactly as the book writes them.
 *
 * @param phrase  the word or phrase, in the book's spelling; empty when the book gives a line without one
 * @param meaning its meaning
 * @param entry   the number of the entry in the dictionary, or {@code null} when the book is not in the dictionary
 */
@Schema(description = "A word or phrase of an ayah and its meaning, both exactly as the book writes them.")
public record DtoWordMeaning(String phrase, String meaning, Integer entry) {
}
