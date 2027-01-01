package io.github.omarsherifsayed.tajweed.business.meaning.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The meanings of an ayah's difficult words.
 *
 * @param books the books that explain a word of it, in order; empty when none does
 */
@Schema(description = "The meanings of an ayah's difficult words, book by book; no book when none explains a word of it.")
public record DtoAyahMeanings(List<DtoMeaningBook> books) {
}
