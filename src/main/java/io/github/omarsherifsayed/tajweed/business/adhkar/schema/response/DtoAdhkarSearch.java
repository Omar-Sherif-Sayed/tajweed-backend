package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A page of what a search found in the books of adhkar, or in those of another kind (the ruqyah, the virtues …).
 *
 * @param hits   the texts: those that hold the words together first, then the others, each in the books' order
 * @param page   the page, from 0
 * @param size   the page's size
 * @param total  how many were found in the book chosen, or in all
 * @param counts the books that hold any, in order
 */
@Schema(description = "A page of what a search found in the books of adhkar.")
public record DtoAdhkarSearch(List<DtoAdhkarSearchHit> hits, int page, int size, int total,
        List<DtoAdhkarBookCount> counts) {
}
