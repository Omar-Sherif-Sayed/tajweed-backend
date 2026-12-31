package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * What one book says of a hadith.
 *
 * @param code       the book's code ({@code HADEETHENC}, {@code FATH_BARI} …)
 * @param title      its title
 * @param author     its author, or {@code null}
 * @param authorDied the hijri year its author died, or {@code null}
 * @param edition    the edition the text follows, or {@code null}
 * @param language   the language of the passages
 * @param sourceUrl  its page: the hadith's own on HadeethEnc, or the book's
 * @param passages   its passages: those on the hadith itself first, then those on its chapter
 */
@Schema(description = "What one book says of a hadith.")
public record DtoHadithExplanation(String code, String title, String author, Integer authorDied, String edition, String language,
                                   String sourceUrl, List<DtoHadithExplanationPassage> passages) {
}
