package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The book the adhkar come from and the second source beside it — shown with every answer (the author, 2026-12-07:
 * both sources, and the Sheikh's official site).
 *
 * @param title        the book's title
 * @param author       its author
 * @param bookUrl      the book on its author's official site, where its PDF is published
 * @param sunnahComUrl the same book on sunnah.com
 * @param notice       what the book's own notice allows
 */
@Schema(description = "The book of the adhkar and its sources.")
public record DtoAdhkarSource(String title, String author, String bookUrl, String sunnahComUrl, String notice) {
}
