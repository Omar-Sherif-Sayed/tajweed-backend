package io.github.omarsherifsayed.tajweed.business.mosque.client;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The settings of the mosques (F46), from {@code tajweed.osm.*} — every value from the environment.
 *
 * @param enabled      whether Overpass is asked at all ({@code OSM_ENABLED}); when off, only kept squares are served
 * @param overpassUrl  the Overpass interpreter ({@code OSM_OVERPASS_URL}; the main public instance by default)
 * @param refreshAfter how old a kept square may be before it is asked again ({@code OSM_REFRESH_AFTER}, 30 days)
 * @param dailyCap     the most Overpass queries a day for the whole app ({@code OSM_DAILY_CAP}) — far under the public
 *                     instance's 10,000 a day for all its users
 * @param timeout      how long an Overpass query may take ({@code OSM_TIMEOUT})
 */
@Validated
@ConfigurationProperties(prefix = "tajweed.osm")
public record OsmProperties(boolean enabled, @NotBlank String overpassUrl, @NotNull Duration refreshAfter,
                            @Min(1) int dailyCap, @NotNull Duration timeout) {
}
