package io.github.omarsherifsayed.tajweed.business.dua.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The books of duas, ruqyah and adhkar and of the Names of Allah.
 *
 * @param books the books, in order
 */
@Schema(description = "The books of duas, ruqyah and adhkar and of the Names of Allah.")
public record DtoDuaBooks(List<DtoDuaBook> books) {
}
