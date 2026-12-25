package io.github.omarsherifsayed.tajweed.business.reciter.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The settings of the seek bar's loudness, under {@code tajweed.waveform}.
 *
 * @param enabled       whether files are read at all ({@code WAVEFORM_ENABLED}); what is kept is served either way
 * @param ffmpeg        the ffmpeg program ({@code FFMPEG_PATH}; default: found on the {@code PATH})
 * @param timeout       how long one file may take, download included, before it is given up
 * @param stall         how long the sound may stop arriving before the file is given up ({@code WAVEFORM_STALL})
 * @param retryAfter    how long a file that failed is left alone
 * @param recheckAfter  the age after which a played surah's file is compared again with its source
 * @param queueCapacity how many files may wait
 * @param parallel      how many files are read at the same time ({@code WAVEFORM_PARALLEL}); one, so that mp3quran is not
 *                      burdened, except while the author's computer reads every recitation once
 */
@Validated
@ConfigurationProperties(prefix = "tajweed.waveform")
public record WaveformProperties(boolean enabled, @NotBlank String ffmpeg, @NotNull Duration timeout,
                                 @NotNull Duration stall,
                                 @NotNull Duration retryAfter, @NotNull Duration recheckAfter,
                                 @Positive int queueCapacity, @Positive int parallel) {
}
