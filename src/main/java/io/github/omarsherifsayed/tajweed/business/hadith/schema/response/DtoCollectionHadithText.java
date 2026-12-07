package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A hadith of a collection in one language, exactly as sunnah.com gives it.
 *
 * @param language      the language code ({@code ar}, {@code en} …)
 * @param chapterNumber the chapter's number in that language, or {@code null}
 * @param chapterTitle  the chapter's title, or {@code null}
 * @param body          the text (HTML as received)
 * @param grades        every grade, in sunnah.com's order
 * @param urn           sunnah.com's id of this text (its page: {@code https://sunnah.com/urn/{urn}}), or {@code null}
 */
@Schema(description = "A hadith in one language, with its grades.")
public record DtoCollectionHadithText(String language, String chapterNumber, String chapterTitle, String body,
                                      List<DtoHadithGrade> grades, Integer urn) {
}
