package io.github.omarsherifsayed.tajweed.business.book.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The printed book a text comes from — shown with every answer.
 *
 * @param code      the book's name in the addresses
 * @param kind      {@code DUA}, {@code RUQYAH}, {@code NAMES}, {@code ADHKAR}, {@code VIRTUES} or {@code KNOWLEDGE}
 * @param title     its title
 * @param author    its author
 * @param edition   the printed edition its text and page numbers follow
 * @param sourceUrl where that edition can be read
 * @param notice    what allows its text to be used: the author's own notice, or a licence
 */
@Schema(description = "The printed book a text comes from.")
public record DtoBookSource(String code, String kind, String title, String author, String edition, String sourceUrl,
        String notice) {
}
