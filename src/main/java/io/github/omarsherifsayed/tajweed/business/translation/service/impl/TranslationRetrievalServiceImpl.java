package io.github.omarsherifsayed.tajweed.business.translation.service.impl;

import io.github.omarsherifsayed.tajweed.business.translation.scheduler.TranslationChoice;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoAyahTranslation;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoSurahTranslations;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoTranslation;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoTranslationSource;
import io.github.omarsherifsayed.tajweed.business.translation.service.TranslationRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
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

    /** The database. */
    private final JdbcTemplate jdbc;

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
        List<DtoTranslationSource> sources = jdbc.query("select pk_id, provider, name, translator, language, "
                + "source_version, source_updated_at, quranenc_key from translation where language = ? "
                + "order by sort_order", (rs, i) -> {
                    boolean quranEnc = TranslationChoice.QURANENC.equals(rs.getString(2));
                    Timestamp updated = rs.getTimestamp(7);
                    String key = rs.getString(8);
                    return new DtoTranslationSource(rs.getInt(1), rs.getString(2),
                            quranEnc ? QURANENC : QURAN_FOUNDATION, quranEnc ? QURANENC_URL : QURAN_FOUNDATION_URL,
                            rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6),
                            updated == null ? null : updated.toInstant(),
                            key == null ? null : "https://quranenc.com/en/browse/" + key);
                }, locale.getLanguage());
        List<DtoTranslation> translations = new ArrayList<>();
        for (DtoTranslationSource source : sources) {
            List<DtoAyahTranslation> ayahs = jdbc.query("select a.number_in_surah, t.text, t.footnotes "
                    + "from translation_text t join ayah a on a.pk_id = t.ayah_id where t.translation_id = ? "
                    + "and a.surah_id = ? order by a.number_in_surah",
                    (rs, i) -> new DtoAyahTranslation(rs.getInt(1), rs.getString(2), rs.getString(3)),
                    source.id(), surahNumber);
            if (!ayahs.isEmpty()) {
                translations.add(new DtoTranslation(source, ayahs));
            }
        }
        return new DtoSurahTranslations(surahNumber, translations);
    }
}
