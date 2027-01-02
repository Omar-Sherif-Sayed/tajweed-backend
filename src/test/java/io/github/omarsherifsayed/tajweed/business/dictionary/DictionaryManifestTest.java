package io.github.omarsherifsayed.tajweed.business.dictionary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryHiding;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryManifest;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.WordRootManifest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves the list of the dictionary's books and the description of the file of the words' roots.
 */
class DictionaryManifestTest {

    @Test
    @DisplayName("Fifty-two books, 250,132 entries with a text, every file with its checksum")
    void lists() {
        // when
        DictionaryManifest manifest = DictionaryManifest.read();

        // then
        assertThat(manifest.source().commit()).matches("[0-9a-f]{40}");
        assertThat(manifest.dictionaries()).hasSize(52).allSatisfy(b -> {
            assertThat(b.code()).matches("[a-z]+");
            assertThat(b.category()).isNotNull();
            assertThat(b.files()).isNotEmpty().allSatisfy(f -> {
                assertThat(f.path()).startsWith("data/" + b.code() + "/");
                assertThat(f.sha256()).matches("[0-9a-f]{64}");
            });
        });
        assertThat(manifest.dictionaries().stream().mapToInt(DictionaryManifest.Book::entryCount).sum())
                .isEqualTo(250_132);
    }

    @Test
    @DisplayName("What is hidden belongs to the books of the list: every entry once, every passage in an entry that stays")
    void hides() {
        // when
        DictionaryHiding hiding = DictionaryHiding.read();

        // then
        List<String> codes = DictionaryManifest.read().dictionaries().stream().map(DictionaryManifest.Book::code).toList();
        assertThat(codes).containsAll(hiding.waiting()).containsAll(hiding.entries().keySet()).containsAll(hiding.passages().keySet());
        assertThat(hiding.entries()).allSatisfy((book, numbers) -> assertThat(numbers).isNotEmpty().doesNotHaveDuplicates());
        assertThat(hiding.passages()).allSatisfy((book, passages) -> assertThat(passages).isNotEmpty().doesNotHaveDuplicates()
                .allSatisfy(p -> assertThat(hiding.entriesOf(book)).doesNotContain(p.number())));
    }

    @Test
    @DisplayName("A hidden passage gives its place to the phrase, and a place inside a word is refused")
    void hidesPassages() {
        // given
        DictionaryHiding hiding = new DictionaryHiding("test", List.of(), Map.of(), Map.of("aaa", List.of(
                new DictionaryHiding.Passage(1, 4, 7), new DictionaryHiding.Passage(1, 12, 15), new DictionaryHiding.Passage(2, 1, 3))));

        // then
        assertThat(hiding.apply("aaa", 1, "one two and six.", "[…]")).isEqualTo("one […] and […].");
        assertThat(hiding.apply("bbb", 1, "one two", "[…]")).isEqualTo("one two");
        assertThat(hiding.mark("aaa")).isNotEqualTo(hiding.mark("bbb"));
        assertThatThrownBy(() -> hiding.apply("aaa", 2, "one two", "[…]")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("The file of the words' roots has its checksum, its counts, its address and its copyright notice")
    void describesTheRoots() {
        // when
        WordRootManifest manifest = WordRootManifest.read();

        // then
        assertThat(manifest.sha256()).matches("[0-9a-f]{64}");
        assertThat(manifest.ayahs()).isEqualTo(6_236);
        assertThat(manifest.words() + manifest.joined().size()).isEqualTo(77_433);
        assertThat(manifest.url()).isEqualTo("https://corpus.quran.com");
        assertThat(manifest.licence()).contains("GNU General Public License", "Kais Dukes");
    }
}
