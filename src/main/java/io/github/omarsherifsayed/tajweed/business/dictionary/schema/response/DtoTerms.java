package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One page of the terms.
 *
 * @param all          how many terms there are
 * @param total        how many answer what was asked
 * @param page         the page, from 0
 * @param size         the terms a page
 * @param letters      the letters, each with its terms
 * @param dictionaries the books they are gathered from, by the year their author died
 * @param terms        the terms of the page
 * @param credit       the project the books' files come from
 */
@Schema(description = "One page of the terms: all of them, those of a letter, or those that answer a search.")
public record DtoTerms(int all, int total, int page, int size, List<DtoTermLetter> letters, List<DtoDictionary> dictionaries,
                       List<DtoTermSummary> terms, DtoCredit credit) {
}
