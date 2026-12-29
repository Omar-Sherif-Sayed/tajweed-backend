package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicScholarChapter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A part with what only its own page shows.
 *
 * @param part     the part
 * @param hadiths  the hadiths its groups open with
 * @param links    the kinships the Quran states between its lives
 * @param chapters chapters by their titles: of the prophets, those of Ibn Kathir that are of no prophet named here; of the Seerah, all those of Ibn Hisham; of the Companions, those of Ibn Hisham that list them by name
 */
@Schema(description = "A part of the Lives with what its page shows.")
public record DtoLifePartPage(DtoLifePart part, List<DtoLifeGroupHadith> hadiths, List<DtoLifeLink> links,
        List<DtoTopicScholarChapter> chapters) {
}
