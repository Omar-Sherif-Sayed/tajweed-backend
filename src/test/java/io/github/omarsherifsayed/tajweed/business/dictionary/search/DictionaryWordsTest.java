package io.github.omarsherifsayed.tajweed.business.dictionary.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Proves the word rules of the dictionary's search.
 */
class DictionaryWordsTest {

    @ParameterizedTest
    @CsvSource({"الكِتَابُ,كتاب", "كِتَابٌ,كتاب", "اللهُ,الله", "الَّذي,الذي", "مَدْرَسَةٌ,مدرسه", "بِئْرٌ,بير", "مُؤْمِن,مومن",
        "آمَنَ,امن", "هـدى,هدي", "إلى,الي", "ر ك ن,ركن", "ماءٌ,ماء"})
    @DisplayName("A word is searched without marks, article or hamza shapes")
    void tidies(String typed, String form) {
        // when
        List<String> forms = DictionaryWords.forms(typed);

        // then
        assertThat(forms).containsExactly(form);
    }

    @ParameterizedTest
    @CsvSource({"والكتاب,كتاب", "بِالكِتَابِ,كتاب", "لِلكتابِ,كتاب", "والله,الله", "لله,الله"})
    @DisplayName("A word joined to a letter and the article is also found alone")
    void findsJoined(String inText, String searched) {
        // when
        List<DictionaryWords.Word> words = DictionaryWords.of(inText);

        // then
        assertThat(words).singleElement().satisfies(w -> assertThat(w.is(searched)).isTrue());
    }

    @Test
    @DisplayName("«والد» and «بالغ» are not cut")
    void leavesShortWordsWhole() {
        assertThat(DictionaryWords.of("والد بالغ")).allSatisfy(w -> assertThat(w.extra()).isNull());
    }

    @Test
    @DisplayName("A word keeps its place in the text, marks included")
    void keepsPlaces() {
        // given
        String text = "قَالَ: «الْعِلْمُ» نُورٌ.";

        // when
        List<DictionaryWords.Word> words = DictionaryWords.of(text);

        // then
        assertThat(words).extracting(w -> text.substring(w.start(), w.end())).containsExactly("قَالَ", "الْعِلْمُ", "نُورٌ");
    }

    @Test
    @DisplayName("A typed word gives the roots it may be")
    void givesRoots() {
        assertThat(DictionaryWords.roots("قال")).contains("قول", "قيل");
        assertThat(DictionaryWords.roots("مَدّ")).contains("مدد");
        assertThat(DictionaryWords.roots("قرء")).contains("قرأ");
        assertThat(DictionaryWords.roots("سؤل")).contains("سأل");
        assertThat(DictionaryWords.roots("ك ت ب")).contains("كتب");
        assertThat(DictionaryWords.roots("طلب العلم")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"الغَفَّار,غفر", "استغفار,غفر", "مؤمن,أمن", "مسؤول,سأل", "قائل,قول", "تقوى,وقي", "صفة,وصف", "شديد,شدد", "أيام,يوم",
            "اضطراب,ضرب", "ازدحام,زحم", "زلزال,زلزل", "ٱلرحمن,رحم"})
    @DisplayName("The root a word comes from is among the roots looked for in the results")
    void givesLikelyRoots(String typed, String root) {
        assertThat(DictionaryWords.likelyRoots(typed)).contains(root).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("A letter that is never added stays in every likely root; a sentence and a very long word have none")
    void limitsLikelyRoots() {
        assertThat(DictionaryWords.likelyRoots("غفار")).allMatch(r -> r.contains("غ") && r.contains("ف") && r.contains("ر"));
        assertThat(DictionaryWords.likelyRoots("طلب العلم")).isEmpty();
        assertThat(DictionaryWords.likelyRoots("سألتمونيهاسألتمونيها")).isEmpty();
        assertThat(DictionaryWords.likelyRoots("abc")).isEmpty();
    }

    @Test
    @DisplayName("The index holds the title under its sign and the words with their positions")
    void buildsTheIndex() {
        // when
        String vector = DictionaryWords.vector("أُمّ حُبَيْن", "الكتاب والكتاب");

        // then
        assertThat(vector.split(" (?=')")).containsExactlyInAnyOrder("'^ام'", "'^حبين'", "'^ام حبين'", "'كتاب':1,2",
                "'والكتاب':2");
        assertThat(DictionaryWords.vector("", "علم")).isEqualTo("'علم':1");
        assertThat(DictionaryWords.headQuery(DictionaryWords.forms("أم حبين"))).isEqualTo("'^ام حبين'");
        assertThat(DictionaryWords.textQuery(List.of("ا", "ب"), true)).isEqualTo("'ا' <-> 'ب'");
        assertThat(DictionaryWords.textQuery(List.of("ا", "ب"), false)).isEqualTo("'ا' & 'ب'");
    }

    @Test
    @DisplayName("A sentence is found where its words follow one another; otherwise each word")
    void findsPlaces() {
        // given
        List<DictionaryWords.Word> words = DictionaryWords.of("طلب العلم نور والعلم طلب");

        // then
        assertThat(DictionaryWords.find(words, List.of("طلب", "علم"))).containsExactly(new int[] {0, 1});
        assertThat(DictionaryWords.find(words, List.of("نور", "طلب"))).containsExactly(new int[] {0, 0},
                new int[] {2, 2}, new int[] {4, 4});
        assertThat(DictionaryWords.find(words, List.of())).isEmpty();
    }
}
