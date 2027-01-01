package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoBookText;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A virtue the book states (F29).
 *
 * @param position     its place in the list
 * @param kind         {@code FADL_AL_DHIKR} (a piece of «فضل الذكر»), {@code CHAPTER} (a dhikr of a chapter on a
 *                     virtue), {@code FOOTNOTE} (a footnote that states a dhikr's virtue) or {@code ITEM} (a dhikr
 *                     that states its own virtue)
 * @param chapter      the part it is in
 * @param chapterTitle that part's title
 * @param item         the dhikr it comes from or belongs to, or {@code null} for «فضل الذكر»
 * @param body         the text: the piece, the dhikr or the footnote, with its footnotes and Quran passages
 */
@Schema(description = "A virtue stated by Hisn al-Muslim.")
public record DtoAdhkarVirtue(int position, String kind, int chapter, String chapterTitle, Integer item,
        DtoBookText body) {
}
