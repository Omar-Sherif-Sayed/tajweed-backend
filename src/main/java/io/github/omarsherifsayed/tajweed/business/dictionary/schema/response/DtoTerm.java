package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A term, with everything the books say of it.
 *
 * @param slug     its name in the addresses
 * @param name     its title, without vowel marks
 * @param books    the books that define it, by the year their author died
 * @param previous the term before it, or {@code null}
 * @param next     the term after it, or {@code null}
 * @param credit   the project the books' files come from
 */
@Schema(description = "A term as each scholar defined it, by the year he died.")
public record DtoTerm(String slug, String name, List<DtoTermBook> books, DtoTermSummary previous, DtoTermSummary next, DtoCredit credit) {
}
