package io.github.omarsherifsayed.tajweed.business.meaning.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * What one book says of an ayah's words.
 *
 * @param code     the book's code; the same as in the dictionary when it is there
 * @param title    its title
 * @param author   its author, or {@code null} when the source does not name one
 * @param version  the version the source publishes, or {@code null} when it has none or it is not known for this text
 * @param credit   the source, to be named with its link wherever the meanings are shown
 * @param meanings the meanings, in the book's order
 */
@Schema(description = "What one book says of an ayah's words, with its name, version and source.")
public record DtoMeaningBook(String code, String title, String author, String version, DtoCredit credit,
                             List<DtoWordMeaning> meanings) {
}
