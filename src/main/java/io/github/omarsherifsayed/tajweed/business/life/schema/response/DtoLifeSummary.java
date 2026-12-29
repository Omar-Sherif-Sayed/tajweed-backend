package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicSurah;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A life in the list of its part.
 *
 * @param code     its code, unique in the part
 * @param nameAr   its Arabic name: a person's, or the title Ibn Hisham gave the event's chapter
 * @param diedAh   the Hijri year of death, or {@code null} when no source here records it
 * @param groups   the codes of its groups
 * @param hadiths  the hadiths of its chapters
 * @param chapters its chapters in the scholars' books
 * @param surahs   how many times the name stands in each surah; empty but for the prophets
 * @param dates    the dates of the event, each in the words of its book
 * @param books    the scholar's books here; for the others the books its chapters are of
 */
@Schema(description = "A life, counted.")
public record DtoLifeSummary(String code, String nameAr, Integer diedAh, List<String> groups, int hadiths, int chapters,
        List<DtoTopicSurah> surahs, List<DtoLifeDate> dates, List<DtoLifeBook> books) {
}
