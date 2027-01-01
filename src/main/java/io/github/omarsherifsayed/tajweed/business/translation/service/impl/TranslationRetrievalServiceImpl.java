package io.github.omarsherifsayed.tajweed.business.translation.service.impl;

import io.github.omarsherifsayed.tajweed.business.translation.repository.TranslationRepository;
import io.github.omarsherifsayed.tajweed.business.translation.scheduler.TranslationChoice;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoAyahTranslation;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoSurahTranslations;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoTranslation;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoTranslationSource;
import io.github.omarsherifsayed.tajweed.business.translation.service.TranslationRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the kept translations of a language, each with the source it was kept from. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TranslationRetrievalServiceImpl implements TranslationRetrievalService {

    /** The Quran Foundation, as credited. */
    static final String QURAN_FOUNDATION = "Quran Foundation";

    /** The Quran Foundation's site. */
    static final String QURAN_FOUNDATION_URL = "https://quran.foundation/";

    /** QuranEnc, as credited — their words of 2026-12-15: «المصدر: QuranEnc.com». */
    static final String QURANENC = "QuranEnc.com";

    /** QuranEnc's site. */
    static final String QURANENC_URL = "https://quranenc.com/";

    /** Reads the translations. */
    private final TranslationRepository repository;

    /**
     * {@inheritDoc}
     *
     * @param surahNumber the surah
     * @param locale      the request's language
     * @return the translations
     */
    @Override
    public DtoSurahTranslations getSurahTranslations(int surahNumber, Locale locale) {
        if (surahNumber < 1 || surahNumber > 114) {
            throw new BaseException(ErrorCode.NOT_FOUND_PATH);
        }
        List<DtoTranslationSource> sources = repository.inLanguage(locale.getLanguage()).stream().map(t -> {
            boolean quranEnc = TranslationChoice.QURANENC.equals(t.provider());
            return new DtoTranslationSource(t.id(), t.provider(), quranEnc ? QURANENC : QURAN_FOUNDATION,
                    quranEnc ? QURANENC_URL : QURAN_FOUNDATION_URL, t.name(), t.translator(), t.language(), t.version(), t.updatedAt(),
                    t.quranEncKey() == null ? null : "https://quranenc.com/en/browse/" + t.quranEncKey());
        }).toList();
        List<DtoTranslation> translations = new ArrayList<>();
        for (DtoTranslationSource source : sources) {
            List<DtoAyahTranslation> ayahs = repository.surah(source.id(), surahNumber);
            if (!ayahs.isEmpty()) {
                translations.add(new DtoTranslation(source, ayahs));
            }
        }
        return new DtoSurahTranslations(surahNumber, translations);
    }
}
