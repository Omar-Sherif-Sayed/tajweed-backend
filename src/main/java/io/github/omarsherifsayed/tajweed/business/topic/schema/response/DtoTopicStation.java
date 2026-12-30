package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A station: the ayahs first, then the chapters of the books of hadith, then those of the scholars.
 *
 * @param topic      its subject
 * @param position   its place, from 1
 * @param title      its title
 * @param path       the titles of all the stations, in order
 * @param quoted     the passages quoted in its chapters, by the order they are quoted in
 * @param tafsirName the book of explanation, or {@code null}
 * @param explained  the passages whose explanation names the station, without those of {@code quoted}
 * @param chapters   the chapters of the books of hadith, whole
 * @param scholars   the chapters of the scholars' books, or some texts of them, by the years their authors died in
 * @param links      the subjects this station leads to
 * @param credits    whose copies the texts are
 */
@Schema(description = "A station whole.")
public record DtoTopicStation(DtoTopicSummary topic, int position, String title, List<String> path, List<DtoTopicPassage> quoted,
        String tafsirName, List<DtoTopicPassage> explained, List<DtoHadithChapter> chapters,
        List<DtoTopicScholarPlace> scholars, List<DtoTopicSummary> links, List<DtoCredit> credits) {
}
