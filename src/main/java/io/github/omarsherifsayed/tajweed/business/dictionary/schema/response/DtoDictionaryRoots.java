package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The roots of a letter.
 *
 * @param letter the first letter
 * @param roots  the roots, in alphabetical order
 */
@Schema(description = "The roots that begin with a letter, in alphabetical order.")
public record DtoDictionaryRoots(String letter, List<DtoDictionaryRoot> roots) {
}
