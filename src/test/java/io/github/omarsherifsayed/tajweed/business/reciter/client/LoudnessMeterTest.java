package io.github.omarsherifsayed.tajweed.business.reciter.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves how samples become one value per tenth of a second.
 */
class LoudnessMeterTest {

    @Test
    @DisplayName("The loudest sample of each tenth of a second, whatever its sign; a last short step counts")
    void keepsTheLoudest() throws IOException {
        byte[] sound = new byte[2 * (800 + 800 + 400)];
        put(sound, 10, (short) 16_384);
        put(sound, 799, (short) 100);
        put(sound, 900, Short.MIN_VALUE);
        put(sound, 1_999, (short) 3_277);
        LoudnessMeter meter = new LoudnessMeter();
        meter.read(new ByteArrayInputStream(sound));
        assertThat(meter.durationMs()).isEqualTo(250);
        byte[] peaks = meter.peaks();
        assertThat(peaks).hasSize(3);
        assertThat(new int[] {peaks[0] & 0xff, peaks[1] & 0xff, peaks[2] & 0xff}).containsExactly(128, 255, 26);
    }

    @Test
    @DisplayName("No sound: no values")
    void readsNothing() throws IOException {
        LoudnessMeter meter = new LoudnessMeter();
        meter.read(new ByteArrayInputStream(new byte[0]));
        assertThat(meter.durationMs()).isZero();
        assertThat(meter.peaks()).isEmpty();
    }

    /**
     * Writes one sample, little-endian.
     *
     * @param sound  the samples
     * @param index  which one
     * @param sample its value
     */
    private static void put(byte[] sound, int index, short sample) {
        sound[2 * index] = (byte) sample;
        sound[2 * index + 1] = (byte) (sample >> 8);
    }
}
