package io.github.omarsherifsayed.tajweed.business.text;

/**
 * A footnote's row.
 *
 * @param id      its key
 * @param chapter its chapter when it stands under the chapter's own text, or {@code null}
 * @param item    its item, or {@code null}
 * @param page    its page
 * @param marker  its number on the page
 * @param text    its text
 */
public record BookFootnote(int id, Integer chapter, Integer item, int page, int marker, String text) implements BookOwned {
}
