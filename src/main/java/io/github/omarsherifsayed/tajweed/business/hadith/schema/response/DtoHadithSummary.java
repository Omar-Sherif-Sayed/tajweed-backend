package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A hadith as a list shows it.
 *
 * @param id            HadeethEnc's id
 * @param title         its title in the request's language, or in Arabic
 * @param titleLanguage the language of {@code title}
 * @param grade         its grade in Arabic, as HadeethEnc states it (e.g. «صحيح»), or {@code null} when it states none —
 *                      so a list such as the virtues (F29) can show it and keep only the authentic
 */
@Schema(description = "A hadith in a list: its id, title and its grade in Arabic as HadeethEnc states it.")
public record DtoHadithSummary(int id, String title, String titleLanguage, String grade) {
}
