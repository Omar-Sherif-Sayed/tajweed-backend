package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A footnote of the book — its takhrij or a note — as printed.
 *
 * @param mark the mark in the text it belongs to: {@code page:marker}, written {@code ⟦page:marker⟧} in the text
 * @param text the footnote
 */
@Schema(description = "A footnote of the book, by its mark.")
public record DtoAdhkarFootnote(String mark, String text) {
}
