package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A word of an ayah and its root.
 *
 * @param word  the word's place among the space-separated parts of {@code DtoAyah.text}, from 0
 * @param root  its root, as the Quranic Arabic Corpus gives it
 * @param first the entry to open: of «المفردات في غريب القرآن» where it has the root, otherwise of the first book that has
 */
@Schema(description = "A word of an ayah, its root, and the entry of the dictionary to open.")
public record DtoWordRoot(int word, String root, DtoDictionaryLink first) {
}
