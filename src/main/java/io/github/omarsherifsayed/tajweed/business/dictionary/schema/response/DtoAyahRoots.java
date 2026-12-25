package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The words of an ayah that lead to the dictionary.
 *
 * @param words  the words whose root is in the dictionary, in order; empty until the roots are read into the database
 * @param credit the source of the roots, to be named with its link wherever they are used
 */
@Schema(description = "The words of an ayah whose root is in the dictionary, and the source of the roots.")
public record DtoAyahRoots(List<DtoWordRoot> words, DtoCredit credit) {
}
