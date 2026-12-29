package io.github.omarsherifsayed.tajweed.business.topic.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A station of a subject's path.
 *
 * @param position its place, from 1
 * @param title    its title: words of the chapter title
 * @param hadiths  its hadiths
 * @param passages the passages quoted in its chapters
 * @param books    the books of its chapters
 */
@Schema(description = "A station, counted.")
public record DtoTopicStationSummary(int position, String title, int hadiths, int passages, List<DtoTopicBook> books) {
}
