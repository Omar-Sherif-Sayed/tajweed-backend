package io.github.omarsherifsayed.tajweed.business.translation.service.impl;

import io.github.omarsherifsayed.tajweed.business.translation.scheduler.TranslationChoice;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoAyahTranslation;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoSurahTranslation;
import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoTranslationSource;
import io.github.omarsherifsayed.tajweed.business.translation.service.TranslationRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the kept translations; the source comes from the reviewed list and the kept name. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TranslationRetrievalServiceImpl implements TranslationRetrievalService {

    /** The provider of every translation kept. */
    static final String PROVIDER = "Quran Foundation";

    /** The provider's site. */
    static final String PROVIDER_URL = "https://quran.foundation/";

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * {@inheritDoc}
     *
     * @param surahNumber the surah
     * @param locale      the request's language
     * @return the translation
     */
    @Override
    public DtoSurahTranslation getSurahTranslation(int surahNumber, Locale locale) {
        if (surahNumber < 1 || surahNumber > 114) {
            throw new BaseException(ErrorCode.NOT_FOUND_PATH);
        }
        Optional<TranslationChoice> choice = TranslationChoice.forLanguage(locale.getLanguage());
        if (choice.isEmpty()) {
            return new DtoSurahTranslation(surahNumber, null, List.of());
        }
        TranslationChoice c = choice.get();
        List<Map<String, Object>> kept = jdbc.queryForList("select name from translation where pk_id = ?", c.id());
        if (kept.isEmpty()) {
            return new DtoSurahTranslation(surahNumber, null, List.of());
        }
        List<DtoAyahTranslation> ayahs = jdbc.query("select a.number_in_surah, t.text from translation_text t "
                + "join ayah a on a.pk_id = t.ayah_id where t.translation_id = ? and a.surah_id = ? "
                + "order by a.number_in_surah", (rs, i) -> new DtoAyahTranslation(rs.getInt(1), rs.getString(2)),
                c.id(), surahNumber);
        if (ayahs.isEmpty()) {
            return new DtoSurahTranslation(surahNumber, null, List.of());
        }
        DtoTranslationSource source = new DtoTranslationSource(c.id(), (String) kept.getFirst().get("name"),
                c.translator(), c.language(), c.quranEncUrl(), PROVIDER, PROVIDER_URL);
        return new DtoSurahTranslation(surahNumber, source, ayahs);
    }
}
