package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One grade of a hadith, with the scholar who gave it, exactly as sunnah.com states it — never one chosen by us.
 *
 * @param gradedBy the scholar, or {@code null} when sunnah.com names none
 * @param grade    the grade
 */
@Schema(description = "A grade of a hadith and who gave it.")
public record DtoHadithGrade(String gradedBy, String grade) {
}
