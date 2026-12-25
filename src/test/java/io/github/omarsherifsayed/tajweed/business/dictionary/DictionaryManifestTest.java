package io.github.omarsherifsayed.tajweed.business.dictionary;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryManifest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves the list of the dictionary's books.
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
}
