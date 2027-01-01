package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The books of duas, ruqyah and adhkar and of the Names of Allah.
 *
 * @param books the books, in order
 */
@Schema(description = "The books of duas, ruqyah and adhkar and of the Names of Allah.")
public record DtoBooks(List<DtoBook> books) {
}
