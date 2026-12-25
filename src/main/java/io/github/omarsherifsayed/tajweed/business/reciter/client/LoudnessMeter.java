package io.github.omarsherifsayed.tajweed.business.reciter.client;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Turns decoded sound (mono, 16-bit little-endian samples) into one byte per tenth of a second: the loudest sample in it.
 * The sound passes through a small buffer, so a surah of three hours takes no more memory than a short one.
 */
final class LoudnessMeter {

    /** Samples a second asked of the decoder: enough for loudness, and little to read. */
    static final int SAMPLE_RATE = 8_000;

    /** How long one value lasts, in milliseconds. */
    static final short STEP_MS = 100;

    /** Samples in one step. */
    private static final int SAMPLES_PER_STEP = SAMPLE_RATE * STEP_MS / 1000;

    /** The largest value a 16-bit sample can have. */
    private static final int FULL_SCALE = 32_768;

    /** The values so far. */
    private final ByteArrayOutputStream peaks = new ByteArrayOutputStream();

    /** How many samples were read. */
    private long samples;

    /** The loudest sample of the current step. */
    private int loudest;

    /**
     * Reads the sound to its end.
     *
     * @param sound the samples
     * @throws IOException if it cannot be read
     */
    void read(InputStream sound) throws IOException {
        byte[] buffer = new byte[16_384];
        int n;
        while ((n = sound.readNBytes(buffer, 0, buffer.length)) > 1) {
            for (int i = 0; i + 1 < n; i += 2) {
                add((short) ((buffer[i] & 0xff) | (buffer[i + 1] << 8)));
            }
        }
        if (samples % SAMPLES_PER_STEP != 0) {
            closeStep();
        }
    }

    /**
     * Adds one sample.
     *
     * @param sample the sample
     */
    private void add(short sample) {
        loudest = Math.max(loudest, Math.abs((int) sample));
        samples++;
        if (samples % SAMPLES_PER_STEP == 0) {
            closeStep();
        }
    }

    /** Writes the current step's value and begins the next. */
    private void closeStep() {
        peaks.write(Math.round(loudest * 255f / FULL_SCALE));
        loudest = 0;
    }

    /**
     * How long the sound lasted.
     *
     * @return milliseconds
     */
    int durationMs() {
        return Math.toIntExact(samples * 1000 / SAMPLE_RATE);
    }

    /**
     * The values.
     *
     * @return one unsigned byte per step
     */
    byte[] peaks() {
        return peaks.toByteArray();
    }
}
