package io.github.omarsherifsayed.tajweed.business.adhkar.text;

/** A row under a part's own text or under a dhikr. */
public interface BookOwned {

    /**
     * The part, when the row is under a part's own text.
     *
     * @return the part, or {@code null}
     */
    Integer chapter();

    /**
     * The dhikr, when the row is under a dhikr.
     *
     * @return the dhikr, or {@code null}
     */
    Integer item();
}
