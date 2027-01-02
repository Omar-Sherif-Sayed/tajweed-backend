package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A letter and how many terms begin with it.
 *
 * @param letter the letter, e.g. {@code ا}
 * @param count  the terms
 */
@Schema(description = "A letter and how many terms begin with it.")
public record DtoTermLetter(String letter, int count) {
}
