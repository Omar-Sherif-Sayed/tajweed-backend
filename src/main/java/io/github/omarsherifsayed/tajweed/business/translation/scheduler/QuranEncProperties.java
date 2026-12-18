package io.github.omarsherifsayed.tajweed.business.translation.scheduler;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The settings of the QuranEnc translation sync, under {@code tajweed.quranenc}.
 *
 * @param enabled      whether the daily look runs ({@code QURANENC_SYNC_ENABLED})
 * @param baseUrl      the API's address ({@code https://quranenc.com/api/v1})
 * @param cron         when the daily look runs: one request for the list of versions, and a whole translation fetched
 *                     only when it is new or its version changed
 * @param delay        the pause before every request — one a second, to be gentle with their server
 * @param recheckAfter how old a translation whose version QuranEnc does not list may be before it is fetched again
 * @param syncOnStart  run the sync once the application has started — by hand before every release of the app, as
 *                     IslamHouse asked (2026-12-15)
 * @param timeout      how long one request may take
 */
@Validated
@ConfigurationProperties(prefix = "tajweed.quranenc")
public record QuranEncProperties(boolean enabled, @NotBlank String baseUrl, @NotBlank String cron,
                                 @NotNull Duration delay, @NotNull Duration recheckAfter, boolean syncOnStart,
                                 @NotNull Duration timeout) {
}
