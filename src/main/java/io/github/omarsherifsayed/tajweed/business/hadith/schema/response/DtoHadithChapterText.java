package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The words of a chapter in one language, as its source gives them.
 *
 * @param language the language
 * @param number   its number in the book, or {@code null}
 * @param title    its title, or {@code null}
 * @param intro    what the author says at its start, or {@code null}
 */
@Schema(description = "A chapter's title and opening words in one language.")
public record DtoHadithChapterText(String language, String number, String title, String intro) {
}
