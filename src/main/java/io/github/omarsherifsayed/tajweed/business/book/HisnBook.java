package io.github.omarsherifsayed.tajweed.business.book;

/**
 * «حصن المسلم» as the search of the books knows it: its texts are in tables of their own, and it stands among the books of
 * adhkar.
 */
public final class HisnBook {

    /** Its code, beside the codes of the table {@code book}. */
    public static final String CODE = "HISN_ALMUSLIM";

    /** Its kind, and that of the books of adhkar beside it. */
    public static final String KIND = "ADHKAR";

    /** Its title. */
    public static final String TITLE = "حصن المسلم من أذكار الكتاب والسنة";

    /** Its author. */
    public static final String AUTHOR = "سعيد بن علي بن وهف القحطاني";

    /** Not instantiated: what is known of the book only. */
    private HisnBook() {
    }
}
