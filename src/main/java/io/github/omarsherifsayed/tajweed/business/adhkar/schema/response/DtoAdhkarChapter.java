package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoBookText;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One part of the book with its adhkar.
 *
 * @param number   its number
 * @param title    its title
 * @param page     its first page
 * @param intro    its own text (the preface, «فضل الذكر»), or {@code null}
 * @param items    its adhkar, in order
 * @param previous the part before, or {@code null}
 * @param next     the part after, or {@code null}
 * @param source   the book and its sources
 */
@Schema(description = "One part of Hisn al-Muslim with its adhkar.")
public record DtoAdhkarChapter(int number, String title, int page, DtoBookText intro, List<DtoDhikr> items,
        Integer previous, Integer next, DtoAdhkarSource source) {
}
