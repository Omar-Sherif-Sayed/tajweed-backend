package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A passage of an explanation, as its book has it.
 *
 * @param number the hadith's number as the book prints it, or {@code null} for what it says of the whole chapter
 * @param volume its volume, or {@code null}
 * @param page   its page, or {@code null}
 * @param text   the text, a line break between paragraphs
 */
@Schema(description = "A passage of an explanation, as its book has it.")
public record DtoHadithExplanationPassage(Integer number, Integer volume, Integer page, String text) {
}
