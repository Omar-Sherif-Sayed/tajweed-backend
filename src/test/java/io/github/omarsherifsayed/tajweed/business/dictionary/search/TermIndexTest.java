package io.github.omarsherifsayed.tajweed.business.dictionary.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Proves how the titles of a term are compared, and what the list of the encyclopedia's entries says.
 */
class TermIndexTest {

    @ParameterizedTest
    @DisplayName("Marks, the article, a joined «و» and the forms of a letter do not make two terms")
    @CsvSource({"الشُّفْعَةُ,شفعه", "وَالْوَسْقُ,وسق", "الحيَاء,حياء", "اسم الفاعل,اسم فاعل", "وصية,وصيه", "والي,والي", "abc,''"})
    void compares(String title, String key) {
        assertThat(TermIndex.key(title)).isEqualTo(key);
    }

    @Test
    @DisplayName("The list names its books and the entries it leaves out, each once")
    void reads() {
        // when
        TermManifest manifest = TermManifest.read();

        // then
        assertThat(manifest.naming()).containsExactly("tarifat", "tawqif", "kulliyyat");
        assertThat(manifest.joining()).containsExactly("talaba", "mutli");
        assertThat(manifest.hidden().values().stream().mapToInt(java.util.List::size).sum()).isEqualTo(213);
        assertThat(manifest.hidden()).allSatisfy((book, numbers) -> assertThat(numbers).doesNotHaveDuplicates());
        assertThat(manifest.allows("tarifat", manifest.hidden().get("tarifat").getFirst())).isFalse();
        assertThat(manifest.allows("tarifat", -1)).isTrue();
    }
}
