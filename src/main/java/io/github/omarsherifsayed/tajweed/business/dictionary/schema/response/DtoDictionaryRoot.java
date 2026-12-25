package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A root.
 *
 * @param root         the root
 * @param dictionaries in how many of the books it is
 * @param first        its first entry
 */
@Schema(description = "A root, in how many books it is, and its first entry.")
public record DtoDictionaryRoot(String root, int dictionaries, DtoDictionaryLink first) {
}
