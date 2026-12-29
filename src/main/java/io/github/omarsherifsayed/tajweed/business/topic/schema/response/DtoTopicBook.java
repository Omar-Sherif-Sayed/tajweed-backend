package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A book in a subject or a station.
 *
 * @param name    its name in the paths of the collections
 * @param titleAr its Arabic title
 * @param titleEn its English title, or {@code null}
 * @param hadiths its hadiths there
 */
@Schema(description = "A book, with its hadiths counted.")
public record DtoTopicBook(String name, String titleAr, String titleEn, int hadiths) {
}
