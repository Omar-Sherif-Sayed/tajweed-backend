package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A book and what it says of a term.
 *
 * @param dictionary the book
 * @param entries    its entries under these letters, in its order
 */
@Schema(description = "A book and its entries about a term.")
public record DtoTermBook(DtoDictionary dictionary, List<DtoTermEntry> entries) {
}
