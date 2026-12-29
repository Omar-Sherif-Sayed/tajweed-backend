package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * How many ayahs of a surah have an explanation that names the subject.
 *
 * @param surah the surah
 * @param ayahs the ayahs
 */
@Schema(description = "A surah, with its ayahs counted.")
public record DtoTopicSurah(int surah, int ayahs) {
}
