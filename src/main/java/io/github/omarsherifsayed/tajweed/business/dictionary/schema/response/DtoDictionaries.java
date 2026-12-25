package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The books of the dictionary and the project their files come from.
 *
 * @param dictionaries the books, in the order they are shown; empty until they are read into the database
 * @param credit       the project, to be named wherever the texts are shown
 */
@Schema(description = "The books of the dictionary, and the project their files come from.")
public record DtoDictionaries(List<DtoDictionary> dictionaries, DtoCredit credit) {
}
