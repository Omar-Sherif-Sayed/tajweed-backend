package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A book, by where it is read.
 *
 * @param kind    {@code COLLECTION}, a collection of hadith; {@code BOOK}, a book read chapter by chapter; {@code TAFSIR}
 * @param code    the collection's name, the book's code or the tafsir's id
 * @param titleAr its Arabic title
 */
@Schema(description = "A book, by where it is read.")
public record DtoLifeBook(String kind, String code, String titleAr) {
}
