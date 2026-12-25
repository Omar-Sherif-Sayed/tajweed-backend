package io.github.omarsherifsayed.tajweed.business.dictionary.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves the reading of the corpus's file.
 */
class CorpusWordsTest {

    @Test
    @DisplayName("Segments of one word are joined, its roots are in Arabic, and the file's other lines are left out")
    void reads() {
        // when
        Map<Integer, List<CorpusWords.Word>> ayahs = CorpusWords.read("# a note\r\n\r\nLOCATION\tFORM\tTAG\tFEATURES\r\n"
                + "(1:1:1:1)\tbi\tP\tPREFIX|bi+\r\n(1:1:1:2)\tsomi\tN\tSTEM|POS:N|LEM:{som|ROOT:smw|M|GEN\r\n"
                + "(1:1:2:1)\t{ll~ahi\tPN\tSTEM|POS:PN|LEM:{ll~ah|ROOT:Alh|GEN\r\n"
                + "(2:7:1:1)\tgi$a`wapN\tN\tSTEM|POS:N|ROOT:g$w|FS\r\n");

        // then
        assertThat(ayahs).containsOnlyKeys(CorpusWords.key(1, 1), CorpusWords.key(2, 7));
        assertThat(ayahs.get(CorpusWords.key(1, 1)).getFirst().roots()).containsExactly("سمو");
        assertThat(ayahs.get(CorpusWords.key(1, 1)).getFirst().consonants()).isEqualTo(CorpusWords.consonants("بِسْمِ"));
        assertThat(ayahs.get(CorpusWords.key(1, 1)).getLast().roots()).containsExactly("أله");
        assertThat(ayahs.get(CorpusWords.key(2, 7)).getFirst().consonants())
                .isEqualTo(CorpusWords.consonants("غِشَـٰوَةٌ"));
    }

    @Test
    @DisplayName("A word out of its order, or a letter that is not in the alphabet, is refused")
    void refuses() {
        assertThatThrownBy(() -> CorpusWords.read("(1:1:2:1)\tx\tN\tSTEM"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> CorpusWords.read("(1:1:1:1)\tx\tN\tROOT:x?y"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("A pause mark and the sajdah sign are not words")
    void tellsWords() {
        assertThat(CorpusWords.isWord("مَا")).isTrue();
        assertThat(CorpusWords.isWord("ۚ")).isFalse();
        assertThat(CorpusWords.isWord("۩")).isFalse();
    }
}
