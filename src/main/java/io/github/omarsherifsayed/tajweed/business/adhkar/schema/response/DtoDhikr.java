package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoBookText;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One dhikr of the book.
 *
 * @param number          its number in the book (1 – 267)
 * @param numberInChapter its number inside its chapter, or {@code null} when the chapter has one dhikr
 * @param page            its page in the official PDF
 * @param body            its text with its footnotes and Quran passages
 * @param repeatCount     how many times it is said, or {@code null} when the book gives no single count
 * @param repeatText      the book's own words for that count, quoted from the dhikr
 * @param sunnah          the dhikr on sunnah.com
 */
@Schema(description = "One dhikr of Hisn al-Muslim.")
public record DtoDhikr(int number, Integer numberInChapter, int page, DtoBookText body, Integer repeatCount,
        String repeatText, DtoDhikrSunnah sunnah) {
}
