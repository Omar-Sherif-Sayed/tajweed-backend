package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The printed edition of a collection that is not sunnah.com's, shown wherever its text is shown.
 *
 * @param author    the book's author
 * @param narrator  who narrates it from him, or {@code null}
 * @param edition   the edition the text follows
 * @param sourceUrl the page of its copy
 * @param notice    its licence, and what was left out of it
 */
@Schema(description = "The edition of a collection that is not sunnah.com's.")
public record DtoHadithEdition(String author, String narrator, String edition, String sourceUrl, String notice) {
}
