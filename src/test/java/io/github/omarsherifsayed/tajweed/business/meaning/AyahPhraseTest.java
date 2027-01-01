package io.github.omarsherifsayed.tajweed.business.meaning;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.omarsherifsayed.tajweed.business.meaning.scheduler.WordMeaningManifest;
import io.github.omarsherifsayed.tajweed.business.meaning.search.AyahPhrase;
import io.github.omarsherifsayed.tajweed.business.meaning.search.AyahPhrase.Place;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves that a phrase of a book, in modern spelling, is found in the spelling of the mushaf, and that what is not there is not.
 */
class AyahPhraseTest {

    /** 2:2, with its pause marks. */
    private static final List<String> BAQARA_2 = List.of("ذَٰلِكَ", "ٱلْكِتَـٰبُ", "لَا", "رَيْبَ", "ۛ", "فِيهِ", "ۛ", "هُدًى", "لِّلْمُتَّقِينَ");

    @Test
    @DisplayName("A phrase is found over a pause mark, from a word's start or after its prefix")
    void finds() {
        assertThat(AyahPhrase.find(BAQARA_2, "لا رَيْبَ فِيهِ")).isEqualTo(new Place(2, 5));
        assertThat(AyahPhrase.find(BAQARA_2, "الْكِتَابُ")).isEqualTo(new Place(1, 1));
        assertThat(AyahPhrase.find(List.of("يَـٰٓأَيُّهَا", "ٱلنَّاسُ"), "يَا أَيُّهَا النَّاسُ")).isEqualTo(new Place(0, 1));
        assertThat(AyahPhrase.find(List.of("وَأَغْطَشَ", "لَيْلَهَا"), "أَغْطَشَ لَيْلَهَا")).isEqualTo(new Place(0, 1));
        assertThat(AyahPhrase.find(List.of("وَإِذَا", "قِيلَ", "لَهُمْ"), "وَإِذَا قِيلَ لَهُمْ")).isEqualTo(new Place(0, 2));
        assertThat(AyahPhrase.find(List.of("وَٱلَّيْلِ", "إِذَا", "سَجَىٰ"), "وَاللَّيْلِ إِذَا سَجَى")).isEqualTo(new Place(0, 2));
    }

    @Test
    @DisplayName("The mushaf's own spellings are found by the consonants, and a word the book gives its article without it")
    void findsOtherSpellings() {
        assertThat(AyahPhrase.find(List.of("ضِعْفَ", "ٱلْحَيَوٰةِ"), "ضِعْفَ الْحَيَاةِ")).isEqualTo(new Place(0, 1));
        assertThat(AyahPhrase.find(List.of("بَيْنَهُمَا", "بَرْزَخٌ"), "الْبَرْزَخُ")).isEqualTo(new Place(1, 1));
    }

    @Test
    @DisplayName("A phrase that is not in the ayah, a part of a word, or two possible places by the consonants give no place")
    void refuses() {
        assertThat(AyahPhrase.find(BAQARA_2, "الْمُفْلِحُونَ")).isNull();
        assertThat(AyahPhrase.find(BAQARA_2, "هُ")).isNull();
        assertThat(AyahPhrase.find(BAQARA_2, "كِتَا")).isNull();
        assertThat(AyahPhrase.find(List.of("قَوْلٌ", "قِيلَ"), "قَالَ")).isNull();
        assertThat(AyahPhrase.find(BAQARA_2, "…")).isNull();
    }

    @Test
    @DisplayName("The reviewed description of the books is whole")
    void readsTheBooks() {
        WordMeaningManifest books = WordMeaningManifest.read();
        assertThat(books.quranEnc().key()).isEqualTo("arabic_seraj");
        assertThat(books.quranEnc().sha256()).matches("[0-9a-f]{64}");
        assertThat(books.entries().dictionary()).isEqualTo("qutayba");
        assertThat(books.entries().placed()).isLessThan(books.entries().numbered());
        assertThat(books.entries().surahs()).containsEntry("بني إسرائيل", 17).hasSize(12);
    }
}
