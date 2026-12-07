package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A Quran passage of the book — the n-th ﴿ ﴾ of its text — to be shown from the Tanzil text in place of the book's
 * own letters ({@code AGENTS.md} §6.1).
 *
 * @param occurrence which ﴿ ﴾ of the text, from 1
 * @param surah      the surah's number
 * @param surahName  its Arabic name
 * @param ayahFrom   the first ayah
 * @param ayahTo     the last ayah
 * @param ayahs      the ayahs from the Tanzil text
 */
@Schema(description = "A Quran passage of the book, from the Tanzil text.")
public record DtoAdhkarQuran(int occurrence, int surah, String surahName, int ayahFrom, int ayahTo,
        List<DtoAdhkarAyah> ayahs) {
}
