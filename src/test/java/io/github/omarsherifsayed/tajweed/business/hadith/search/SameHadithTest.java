package io.github.omarsherifsayed.tajweed.business.hadith.search;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.omarsherifsayed.tajweed.business.text.search.SearchWords;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves how an explained hadith is found in a text by its words, on made-up words that are no hadith.
 */
class SameHadithTest {

    /** Nine made-up words: seven threes, a short one. */
    private static final String SHORT = "one two three four five six seven eight nine";

    @Test
    @DisplayName("A text that holds the words is found, whatever stands around them; one that holds a part of a short one is not")
    void findsTheWords() {
        SameHadith same = new SameHadith(Map.of(1, SearchWords.plain(SHORT)));
        assertThat(same.in(SearchWords.plain("narrators " + SHORT + " and more"))).containsExactly(1);
        assertThat(same.in(SearchWords.plain("one two three four five six other words"))).isEmpty();
        assertThat(same.in(SearchWords.plain("nothing of it here"))).isEmpty();
        assertThat(same.in(SearchWords.plain("two"))).isEmpty();
    }

    @Test
    @DisplayName("A long one is found by most of its words, and the nearest comes first")
    void findsMostOfALongOne() {
        StringBuilder words = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            words.append("w").append(i).append(' ');
        }
        String whole = words.toString();
        SameHadith same = new SameHadith(Map.of(1, SearchWords.plain(whole + whole.replace("w", "z")), 2, SearchWords.plain(whole + "a b c")));
        assertThat(same.in(SearchWords.plain(whole))).containsExactly(2);
        assertThat(same.in(SearchWords.plain(whole + whole.replace("w", "z")))).containsExactly(1, 2);
    }

    @Test
    @DisplayName("Words that many share do not count, and one with too few others is not looked for")
    void leavesOutWhatManyShare() {
        Map<Integer, String> many = new LinkedHashMap<>();
        for (int i = 0; i < 31; i++) {
            many.put(i, SearchWords.plain("said the teacher of all people x" + i));
        }
        assertThat(new SameHadith(many).in(SearchWords.plain("said the teacher of all people x3"))).isEmpty();
    }
}
