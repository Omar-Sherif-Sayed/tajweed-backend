package io.github.omarsherifsayed.tajweed.business.dua.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The books of duas and ruqyah.
 *
 * @param books the books, in order
 */
@Schema(description = "The books of duas and ruqyah.")
public record DtoDuaBooks(List<DtoDuaBook> books) {
}
