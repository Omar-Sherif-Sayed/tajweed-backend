package io.github.omarsherifsayed.tajweed.business.hadith.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves how the Names are cut out of a list, on a short made-up sentence that is no hadith.
 */
class HadithNamesTest {

    /** A sentence for the test only. */
    private static final String TEXT = "<p>TEST ONLY بداية القائمة: اللَّهُ الَّذِي لاَ إِلَهَ إِلاَّ هُوَ الرَّحْمَنُ مَالِكُ الْمُلْكِ "
            + "الْمَلِكُ ذُو الْجَلاَلِ وَالإِكْرَامِ الرَّحْمَنُ ‏.‏ انتهت</p>";

    @Test
    @DisplayName("Each Name is kept as written and in its order, a Name of several words whole, a repeated one twice")
    void cutsTheNames() {
        assertThat(HadithNames.of(TEXT, "بداية القائمة", "والإكرام الرحمن")).containsExactly("اللَّهُ", "الرَّحْمَنُ",
                "مَالِكُ الْمُلْكِ", "الْمَلِكُ", "ذُو الْجَلاَلِ وَالإِكْرَامِ", "الرَّحْمَنُ");
    }

    @Test
    @DisplayName("A text without the expected words gives no list")
    void givesNothingWithoutTheWords() {
        assertThat(HadithNames.of(TEXT, "كلام آخر", "الرحمن")).isEmpty();
        assertThat(HadithNames.of(TEXT, "بداية القائمة", "كلام آخر")).isEmpty();
    }
}
