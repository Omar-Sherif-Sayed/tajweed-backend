package io.github.omarsherifsayed.tajweed.business.dictionary;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryManifest;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.WordRootManifest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves the list of the dictionary's books and the description of the file of the words' roots.
 */
class DictionaryManifestTest {

    @Test
    @DisplayName("Fifty-three books, 256,051 entries with a text, every file with its checksum")
    void lists() {
        // when
        DictionaryManifest manifest = DictionaryManifest.read();

        // then
        assertThat(manifest.source().commit()).matches("[0-9a-f]{40}");
        assertThat(manifest.dictionaries()).hasSize(53).allSatisfy(b -> {
            assertThat(b.code()).matches("[a-z]+");
            assertThat(b.category()).isNotNull();
            assertThat(b.files()).isNotEmpty().allSatisfy(f -> {
                assertThat(f.path()).startsWith("data/" + b.code() + "/");
                assertThat(f.sha256()).matches("[0-9a-f]{64}");
            });
        });
        assertThat(manifest.dictionaries().stream().mapToInt(DictionaryManifest.Book::entryCount).sum())
                .isEqualTo(256_051);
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
