package io.github.omarsherifsayed.tajweed.business.hadith.scheduler;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The settings of the sunnah.com sync, under {@code tajweed.sunnah-com}. Their terms (2026-12-07): at most 5 requests
 * a second and 5,000 a day, our own copy refreshed at least monthly, the key kept on the server.
 *
 * @param enabled        whether the scheduled sync runs ({@code SUNNAH_SYNC_ENABLED})
 * @param apiKey         the key, only from the environment ({@code SUNNAH_API_KEY}); without it the sync does nothing
 * @param baseUrl        the API's address ({@code https://api.sunnah.com/v1})
 * @param cron           when the hourly look runs; it syncs only when due and while the day's requests last
 * @param delay          the pause before every request — 250 ms, four a second, under their five
 * @param dailyRequests  the requests allowed in one day (UTC) — 4,500, a margin under their 5,000
 * @param refreshAfter   how old a book may be before it is fetched again (25 days, under their month)
 * @param timeout        how long one request may take
 */
@Validated
@ConfigurationProperties(prefix = "tajweed.sunnah-com")
public record SunnahComProperties(boolean enabled, String apiKey, @NotBlank String baseUrl, @NotBlank String cron,
                                  @NotNull Duration delay, @Min(1) int dailyRequests, @NotNull Duration refreshAfter,
                                  @NotNull Duration timeout) {

    /**
     * Whether a key is set.
     *
     * @return {@code true} when the environment gives one
     */
    public boolean hasKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * The settings without the key, so that a log or an error never shows it.
     *
     * @return a description
     */
    @Override
    public String toString() {
        return "SunnahComProperties[enabled=" + enabled + ", key=" + (hasKey() ? "set" : "not set") + ", baseUrl="
                + baseUrl + "]";
    }
}
