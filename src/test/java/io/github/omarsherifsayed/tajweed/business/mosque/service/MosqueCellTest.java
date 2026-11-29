package io.github.omarsherifsayed.tajweed.business.mosque.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Proves the half-degree squares of the mosques (F46): reading, edges, and the square a point lies in. */
class MosqueCellTest {

    @Test
    @DisplayName("A square is read with its edges; Cairo lies in 60:62")
    void readsASquareAndItsEdges() {
        // when
        MosqueCell cairo = MosqueCell.parse("60:62");

        // then
        assertThat(cairo).isEqualTo(new MosqueCell(60, 62));
        assertThat(cairo.south()).isEqualTo(30.0);
        assertThat(cairo.north()).isEqualTo(30.5);
        assertThat(cairo.west()).isEqualTo(31.0);
        assertThat(cairo.east()).isEqualTo(31.5);
        assertThat(MosqueCell.of(30.0444, 31.2357)).isEqualTo(cairo);
        assertThat(cairo.key()).isEqualTo("60:62");
    }

    @Test
    @DisplayName("South and west of zero round down; the far edges stay inside the world")
    void handlesNegativesAndEdges() {
        // then
        assertThat(MosqueCell.of(-33.92, 18.42)).isEqualTo(new MosqueCell(-68, 36));
        assertThat(MosqueCell.of(-0.1, -0.1)).isEqualTo(new MosqueCell(-1, -1));
        assertThat(MosqueCell.of(90, 180)).isEqualTo(new MosqueCell(179, 359));
        assertThat(MosqueCell.parse("-68:36")).isEqualTo(new MosqueCell(-68, 36));
    }

    @Test
    @DisplayName("Anything else is not a square")
    void refusesWhatIsNotASquare() {
        // then
        assertThat(MosqueCell.parse(null)).isNull();
        assertThat(MosqueCell.parse("abc")).isNull();
        assertThat(MosqueCell.parse("60,62")).isNull();
        assertThat(MosqueCell.parse("180:0")).isNull();
        assertThat(MosqueCell.parse("0:360")).isNull();
        assertThat(MosqueCell.parse("1:2:3")).isNull();
    }
}
