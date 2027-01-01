package io.github.omarsherifsayed.tajweed.business.text;

/** A row under a chapter's own text or under an item: a dua, a dhikr, a paragraph. */
public interface BookOwned {

    /**
     * The chapter, when the row is under a chapter's own text.
     *
     * @return the chapter, or {@code null}
     */
    Integer chapter();

    /**
     * The item, when the row is under an item.
     *
     * @return the item, or {@code null}
     */
    Integer item();
}
