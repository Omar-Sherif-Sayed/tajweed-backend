package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A place in a text, in UTF-16 units — the way Java and JavaScript count.
 *
 * @param start where it starts
 * @param end   where it ends (not included)
 */
@Schema(description = "A place in a text to be highlighted: start (included) and end (not included), in UTF-16 units.")
public record DtoTextRange(int start, int end) {
}
