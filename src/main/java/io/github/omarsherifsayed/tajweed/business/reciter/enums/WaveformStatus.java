package io.github.omarsherifsayed.tajweed.business.reciter.enums;

/**
 * Whether a surah's loudness can be drawn.
 */
public enum WaveformStatus {

    /** The values are in the answer. */
    READY,

    /** The file is being read, or waits its turn: ask again in a little while. */
    COMPUTING,

    /** There is nothing to read, or reading it failed: draw the plain bar. */
    UNAVAILABLE
}
