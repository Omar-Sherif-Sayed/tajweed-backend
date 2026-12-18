package io.github.omarsherifsayed.tajweed.business.translation.service;

import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoSurahTranslations;
import java.util.Locale;

/** Reads a surah's translations of the meanings. */
public interface TranslationRetrievalService {

    /**
     * Every kept translation of a surah in the request's language, each with its source.
     *
     * @param surahNumber the surah, 1 to 114
     * @param locale      the request's language
     * @return the translations, none when the language has none
     */
    DtoSurahTranslations getSurahTranslations(int surahNumber, Locale locale);
}
