package io.github.omarsherifsayed.tajweed.business.reciter.client;

/**
 * What is kept of a surah's audio file: its loudness, never its sound.
 *
 * @param length     the file's size in bytes, or {@code null} when the provider does not say
 * @param etag       the file's {@code ETag}, or {@code null}
 * @param durationMs the decoded duration
 * @param stepMs     how long one value lasts
 * @param peaks      the loudest sample of each step, 0 to 255 (one unsigned byte each)
 */
public record SurahLoudness(Long length, String etag, int durationMs, short stepMs, byte[] peaks) {
}
