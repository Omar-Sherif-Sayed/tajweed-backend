package io.github.omarsherifsayed.tajweed.business.adhkar.text;

/**
 * A footnote's row.
 *
 * @param id      its key
 * @param chapter its part, or {@code null}
 * @param item    its dhikr, or {@code null}
 * @param page    its page
 * @param marker  its number on the page
 * @param text    its text
 */
public record BookFootnote(int id, Integer chapter, Integer item, int page, int marker, String text) implements BookOwned {
}
