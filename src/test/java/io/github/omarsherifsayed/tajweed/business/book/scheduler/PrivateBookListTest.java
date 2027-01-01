package io.github.omarsherifsayed.tajweed.business.book.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.omarsherifsayed.tajweed.business.cause.RevelationCauses;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves that what points into the private books was made from the files that are read.
 */
class PrivateBookListTest {

    @Test
    @DisplayName("The places of the causes of revelation were taken from the very files that are read")
    void causes() {
        assertThat(RevelationCauses.read().books()).isNotEmpty().allSatisfy(c -> assertThat(PrivateBookImport.BOOKS)
                .filteredOn(b -> b.code().equals(c.code())).singleElement().extracting(b -> b.book().sha256()).isEqualTo(c.sha256()));
    }
}
