package io.github.omarsherifsayed.tajweed.business.translation.repository;

import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoAyahTranslation;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the translations of the meanings.
 */
@Repository
@RequiredArgsConstructor
public class TranslationRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The translations kept in a language.
     *
     * @param language the language
     * @return the translations, in the order they are shown
     */
    public List<Translation> inLanguage(String language) {
        return jdbc.query("select pk_id, provider, name, translator, language, source_version, source_updated_at, quranenc_key "
                + "from translation where language = ? order by sort_order", (rs, n) -> {
                    Timestamp updated = rs.getTimestamp(7);
                    return new Translation(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                            rs.getString(6), updated == null ? null : updated.toInstant(), rs.getString(8));
                }, language);
    }

    /**
     * A surah in a translation.
     *
     * @param translation the translation's key
     * @param surah       the surah
     * @return its ayahs, in order
     */
    public List<DtoAyahTranslation> surah(int translation, int surah) {
        return jdbc.query("select a.number_in_surah, t.text, t.footnotes from translation_text t join ayah a on a.pk_id = t.ayah_id "
                + "where t.translation_id = ? and a.surah_id = ? order by a.number_in_surah",
                (rs, n) -> new DtoAyahTranslation(rs.getInt(1), rs.getString(2), rs.getString(3)), translation, surah);
    }

    /**
     * A translation's row.
     *
     * @param id          its key
     * @param provider    who gives it
     * @param name        its name
     * @param translator  its translator, or {@code null}
     * @param language    its language
     * @param version     its source's version, or {@code null}
     * @param updatedAt   when its source changed it, or {@code null}
     * @param quranEncKey its name in QuranEnc's addresses, or {@code null}
     */
    public record Translation(int id, String provider, String name, String translator, String language, String version,
            Instant updatedAt, String quranEncKey) {
    }
}
