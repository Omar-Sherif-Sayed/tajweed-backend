package io.github.omarsherifsayed.tajweed.business.topic.repository;

import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the explanation of a passage.
 */
@Repository
@RequiredArgsConstructor
public class PassageTafsirRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * What a tafsir says of some ayahs; a text may cover several.
     *
     * @param tafsir the tafsir's key
     * @param surah  the surah
     * @param from   the first ayah
     * @param to     the last ayah
     * @return its texts, in the mushaf's order
     */
    public List<String> texts(int tafsir, int surah, int from, int to) {
        return jdbc.queryForList("select t.text from tafsir_text t join ayah a on a.pk_id = t.ayah_id join ayah z on z.pk_id = t.ayah_to_id "
                + "where t.tafsir_id = ? and a.surah_id = ? and a.number_in_surah <= ? and z.number_in_surah >= ? order by t.ayah_id",
                String.class, tafsir, surah, to, from);
    }

    /**
     * A tafsir's name.
     *
     * @param tafsir its key
     * @return its Arabic name, or nothing when it was not fetched yet
     */
    public Optional<String> name(int tafsir) {
        return jdbc.queryForList("select name_ar from tafsir where pk_id = ?", String.class, tafsir).stream().findFirst();
    }
}
