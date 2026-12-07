package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The same dhikr on sunnah.com — the second source (the author, 2026-12-07).
 *
 * @param number  its number in sunnah.com's «Hisn al-Muslim»
 * @param url     its page on sunnah.com
 * @param english sunnah.com's English translation, or {@code null} until it is fetched
 */
@Schema(description = "The dhikr on sunnah.com.")
public record DtoDhikrSunnah(String number, String url, String english) {
}
