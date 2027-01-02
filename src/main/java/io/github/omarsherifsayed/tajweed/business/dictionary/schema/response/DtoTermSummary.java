package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A term in a list.
 *
 * @param slug         its name in the addresses
 * @param name         its title, without vowel marks
 * @param dictionaries the codes of the books that define it, by the year their author died
 */
@Schema(description = "A term in a list, with the books that define it.")
public record DtoTermSummary(String slug, String name, List<String> dictionaries) {
}
