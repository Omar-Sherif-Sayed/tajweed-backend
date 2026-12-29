package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A life, whole: the ayahs first, then the hadiths, then the books by the years their authors died in.
 *
 * @param part           its part
 * @param life           the life, counted
 * @param groups         its groups
 * @param position       its place in the part, from 1
 * @param total          the lives of the part
 * @param path           the events of the same stage, in order; empty but for the Seerah
 * @param previous       the life before it, or {@code null}
 * @param next           the life after it, or {@code null}
 * @param named          the ayahs in which a prophet's name stands, each with its explanation
 * @param quoted         the places of the Quran its first scholar quotes in these chapters, joined, in the order of the mushaf
 * @param hadithChapters its chapters in the books of hadith, whole, the two Sahihs first
 * @param chapters       its chapters in the scholars' books
 * @param links          the kinships the Quran states of him
 * @param tafsirName     the book of explanation, or {@code null} when it was not fetched yet
 * @param credits        whom the texts are from
 */
@Schema(description = "A life, whole.")
public record DtoLife(String part, DtoLifeSummary life, List<DtoLifeGroup> groups, int position, int total, List<DtoLifeName> path,
        DtoLifeName previous, DtoLifeName next, List<DtoTopicPassage> named, List<DtoLifePlace> quoted,
        List<DtoHadithChapter> hadithChapters, List<DtoLifeChapter> chapters, List<DtoLifeLink> links, String tafsirName,
        List<DtoCredit> credits) {
}
