package io.github.omarsherifsayed.tajweed.business.quran.service;

import io.github.omarsherifsayed.tajweed.business.quran.schema.response.DtoSurah;
import java.util.List;
import java.util.Locale;

/**
 * The meanings of the surahs' names in the interface languages, from the Quran Foundation's chapters (scope
 * {@code content.quran.read}, granted to the app — checked 2026-11-29): {@code LANG-02}, {@code P1-D3}.
 */
public interface SurahMeaningService {

    /**
     * The surahs with the meaning of each name in the request's language, where the Quran Foundation has one in that
     * language; otherwise the surahs as they are. Never fails: when the Quran Foundation cannot be reached, the names
     * from Tanzil's metadata stand alone.
     *
     * @param surahs the surahs
     * @param locale the request's language
     * @return the surahs, in the same order
     */
    List<DtoSurah> withMeanings(List<DtoSurah> surahs, Locale locale);
}
