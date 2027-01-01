package io.github.omarsherifsayed.tajweed.business.text.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves the rules of the hadiths' search on made-up words, never on a hadith.
 */
class SearchWordsTest {

    @Test
    @DisplayName("Marks, forms of a letter, markup and apostrophes do not count, in the text and in what is typed")
    void tidies() {
        assertThat(SearchWords.plain("<p>كِتَابٌ‏ ـ أَخْضَرُ</p>")).isEqualTo(SearchWords.plain("كتاب اخضر"));
        assertThat(SearchWords.words("مدرسة")).isEqualTo(SearchWords.words("مدرسه"));
        assertThat(SearchWords.words("على")).isEqualTo(SearchWords.words("علي"));
        assertThat(SearchWords.words("سؤال ٤٢")).isEqualTo(SearchWords.words("سوال 42"));
        assertThat(SearchWords.words("Aa’isha's  «Café»")).containsExactly("aaishas", "cafe");
        assertThat(SearchWords.plain("a [quran sura=\"1\"]b[/quran]&nbsp;c")).isEqualTo(" a b c ");
        assertThat(SearchWords.words(" ، . ")).isEmpty();
        assertThat(SearchWords.plain("كتاب").chars()).allMatch(c -> c < 256);
    }

    @Test
    @DisplayName("The words together come before every word apart; a joined و or ال is still the word")
    void ranks() {
        String text = SearchWords.plain("قرأ الولد والكتاب الأخضر على المكتب");
        assertThat(SearchWords.match(text, SearchWords.words("كتاب الاخضر"))).isEqualTo(SearchWords.TOGETHER);
        assertThat(SearchWords.match(text, SearchWords.words("المكتب"))).isEqualTo(SearchWords.TOGETHER);
        assertThat(SearchWords.match(text, SearchWords.words("المكتب الولد"))).isEqualTo(SearchWords.EVERY_WORD);
        assertThat(SearchWords.match(text, SearchWords.words("كتا"))).isEqualTo(SearchWords.EVERY_WORD);
        assertThat(SearchWords.match(text, SearchWords.words("كتاب أزرق"))).isEqualTo(SearchWords.NONE);
        assertThat(SearchWords.isArabic(text)).isTrue();
        assertThat(SearchWords.isArabic(SearchWords.plain("green book"))).isFalse();
    }
}
