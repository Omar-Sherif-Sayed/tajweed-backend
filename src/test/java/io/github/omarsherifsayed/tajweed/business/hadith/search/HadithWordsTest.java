package io.github.omarsherifsayed.tajweed.business.hadith.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves the rules of the hadiths' search on made-up words, never on a hadith.
 */
class HadithWordsTest {

    @Test
    @DisplayName("Marks, forms of a letter, markup and apostrophes do not count, in the text and in what is typed")
    void tidies() {
        assertThat(HadithWords.plain("<p>كِتَابٌ‏ ـ أَخْضَرُ</p>")).isEqualTo(HadithWords.plain("كتاب اخضر"));
        assertThat(HadithWords.words("مدرسة")).isEqualTo(HadithWords.words("مدرسه"));
        assertThat(HadithWords.words("على")).isEqualTo(HadithWords.words("علي"));
        assertThat(HadithWords.words("سؤال ٤٢")).isEqualTo(HadithWords.words("سوال 42"));
        assertThat(HadithWords.words("Aa’isha's  «Café»")).containsExactly("aaishas", "cafe");
        assertThat(HadithWords.plain("a [quran sura=\"1\"]b[/quran]&nbsp;c")).isEqualTo(" a b c ");
        assertThat(HadithWords.words(" ، . ")).isEmpty();
        assertThat(HadithWords.plain("كتاب").chars()).allMatch(c -> c < 256);
    }

    @Test
    @DisplayName("The words together come before every word apart; a joined و or ال is still the word")
    void ranks() {
        String text = HadithWords.plain("قرأ الولد والكتاب الأخضر على المكتب");
        assertThat(HadithWords.match(text, HadithWords.words("كتاب الاخضر"))).isEqualTo(HadithWords.TOGETHER);
        assertThat(HadithWords.match(text, HadithWords.words("المكتب"))).isEqualTo(HadithWords.TOGETHER);
        assertThat(HadithWords.match(text, HadithWords.words("المكتب الولد"))).isEqualTo(HadithWords.EVERY_WORD);
        assertThat(HadithWords.match(text, HadithWords.words("كتا"))).isEqualTo(HadithWords.EVERY_WORD);
        assertThat(HadithWords.match(text, HadithWords.words("كتاب أزرق"))).isEqualTo(HadithWords.NONE);
        assertThat(HadithWords.isArabic(text)).isTrue();
        assertThat(HadithWords.isArabic(HadithWords.plain("green book"))).isFalse();
    }
}
