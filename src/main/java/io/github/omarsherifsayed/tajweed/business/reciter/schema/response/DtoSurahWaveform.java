package io.github.omarsherifsayed.tajweed.business.reciter.schema.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.omarsherifsayed.tajweed.business.reciter.enums.WaveformStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The loudness of a surah file, for the seek bar.
 *
 * @param status     whether the values are here
 * @param durationMs the file's duration, when ready
 * @param stepMs     how long one value lasts, when ready
 * @param peaks      one unsigned byte per step (0 to 255), when ready; base64 in the JSON
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "The loudness of a surah file; the values are present only when the status is READY.")
public record DtoSurahWaveform(WaveformStatus status, Integer durationMs, Integer stepMs,
                               @Schema(type = "string", format = "byte") byte[] peaks) {

    /**
     * An answer without values.
     *
     * @param status {@code COMPUTING} or {@code UNAVAILABLE}
     * @return the answer
     */
    public static DtoSurahWaveform without(WaveformStatus status) {
        return new DtoSurahWaveform(status, null, null, null);
    }
}
