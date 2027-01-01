package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One of the Names of Allah as the book lists it.
 *
 * @param number  the book's own number, from 1 to 99
 * @param name    the Name as the title of its entry writes it
 * @param chapter the place in the book of the chapter that explains it; one chapter can explain several Names
 */
@Schema(description = "One of the Names of Allah and the chapter that explains it.")
public record DtoNameOfAllah(int number, String name, int chapter) {
}
