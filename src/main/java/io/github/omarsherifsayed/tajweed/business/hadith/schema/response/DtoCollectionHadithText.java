package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoQuranPassage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A hadith of a collection in one language, exactly as its source gives it.
 *
 * @param language      the language code ({@code ar}, {@code en} …)
 * @param chapterNumber the chapter's number in that language, or {@code null}
 * @param chapterTitle  the chapter's title, or {@code null}
 * @param body          sunnah.com's text (HTML as received), or a book's own plain text with its Quran between ﴿ ﴾
 * @param grades        every grade, in sunnah.com's order
 * @param urn           sunnah.com's id of this text (its page: {@code https://sunnah.com/urn/{urn}}), or {@code null}
 * @param quran         the Quran passages of a plain text, the n-th for its n-th ﴿ ﴾; {@code null} for sunnah.com's HTML
 */
@Schema(description = "A hadith in one language, with its grades.")
public record DtoCollectionHadithText(String language, String chapterNumber, String chapterTitle, String body,
                                      List<DtoHadithGrade> grades, Integer urn,
                                      List<DtoQuranPassage> quran) {
}
