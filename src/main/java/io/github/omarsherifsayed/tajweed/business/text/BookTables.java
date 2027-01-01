package io.github.omarsherifsayed.tajweed.business.text;

/** The two sets of tables, of one shape, that hold the texts of books with their footnotes and Quran passages. */
public enum BookTables {

    /** «حصن المسلم» alone: {@code hisn_*}. */
    HISN("hisn_", "marker"),

    /** Every other book: {@code book_*}. */
    BOOK("book_", "position");

    /** What the names of its tables start with. */
    private final String prefix;

    /** Its column of a footnote's number on the page. */
    private final String marker;

    /**
     * A set of tables.
     *
     * @param prefix what the names of its tables start with
     * @param marker its column of a footnote's number on the page
     */
    BookTables(String prefix, String marker) {
        this.prefix = prefix;
        this.marker = marker;
    }

    /**
     * What the names of its tables start with.
     *
     * @return {@code hisn_} or {@code book_}
     */
    public String prefix() {
        return prefix;
    }

    /**
     * Its column of a footnote's number on the page.
     *
     * @return the column
     */
    public String marker() {
        return marker;
    }
}
