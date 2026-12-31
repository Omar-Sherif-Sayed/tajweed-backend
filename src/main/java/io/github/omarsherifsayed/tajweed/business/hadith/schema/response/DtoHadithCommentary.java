package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A scholar's commentary on a collection, read under its hadiths.
 *
 * @param code       its code ({@code FATH_BARI})
 * @param title      its title
 * @param author     its author
 * @param authorDied the hijri year its author died
 * @param collection the name of the collection it explains
 * @param hadiths    how many of its hadiths it explains here
 */
@Schema(description = "A scholar's commentary on a collection, read under its hadiths.")
public record DtoHadithCommentary(String code, String title, String author, int authorDied, String collection, int hadiths) {
}
