package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoPassageAyah;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A passage of the Quran in a subject, from the Tanzil text, with its explanation.
 *
 * @param surah     the surah
 * @param surahName its Arabic name
 * @param ayahFrom  the first ayah
 * @param ayahTo    the last ayah
 * @param ayahs     the ayahs, without the basmala that opens a surah
 * @param tafsir    the texts of «التفسير الميسر» on these ayahs, as stored; empty when it was not asked for
 */
@Schema(description = "A passage of the Quran from the Tanzil text, with its explanation.")
public record DtoTopicPassage(int surah, String surahName, int ayahFrom, int ayahTo, List<DtoPassageAyah> ayahs,
        List<String> tafsir) {
}
