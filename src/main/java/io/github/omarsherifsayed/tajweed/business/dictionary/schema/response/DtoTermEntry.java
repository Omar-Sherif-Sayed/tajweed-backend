package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What one book says of a term.
 *
 * @param number  the entry's number in the book
 * @param head    its title, as the book has it
 * @param volume  the volume
 * @param page    the page, or {@code null} where the source does not give it
 * @param chapter the chapter
 * @param text    its text, as the book has it
 */
@Schema(description = "One entry of a book about a term, whole.")
public record DtoTermEntry(int number, String head, int volume, Integer page, String chapter, String text) {
}
