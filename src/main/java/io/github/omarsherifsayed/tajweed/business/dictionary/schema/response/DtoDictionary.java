package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.github.omarsherifsayed.tajweed.business.dictionary.enums.DictionaryCategory;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A book of the dictionary.
 *
 * @param code           its code, used in the addresses
 * @param category       its kind
 * @param title          its title
 * @param author         its author
 * @param deathYearHijri the Hijri year its author died
 * @param edition        the printed edition, or {@code null}
 * @param publisher      that edition's publisher, or {@code null}
 * @param sourceUrl      the page of that edition
 * @param entryCount     how many entries it has
 */
@Schema(description = "A book of the dictionary: kind, title, author, edition and the number of its entries.")
public record DtoDictionary(String code, DictionaryCategory category, String title, String author,
                            int deathYearHijri, String edition, String publisher, String sourceUrl, int entryCount) {
}
