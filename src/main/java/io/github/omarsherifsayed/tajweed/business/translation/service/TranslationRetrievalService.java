package io.github.omarsherifsayed.tajweed.business.translation.service;

import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoSurahTranslation;
import java.util.Locale;

/** Reads a surah's translation of the meanings. */
public interface TranslationRetrievalService {

    /**
     * A surah's translation in the request's language, with its source.
     *
     * @param surahNumber the surah, 1 to 114
     * @param locale      the request's language
     * @return the translation, or one without a source when the language has none
     */
    DtoSurahTranslation getSurahTranslation(int surahNumber, Locale locale);
}
