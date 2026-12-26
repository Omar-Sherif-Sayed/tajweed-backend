package io.github.omarsherifsayed.tajweed.business.dua.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A book with the list of its chapters.
 *
 * @param source   the book
 * @param chapters its chapters, in order
 * @param names    the Names of Allah it explains, in its numbers; empty for the duas and the ruqyah
 */
@Schema(description = "A book with the list of its chapters.")
public record DtoDuaBook(DtoDuaSource source, List<DtoDuaChapterSummary> chapters, List<DtoDuaName> names) {
}
