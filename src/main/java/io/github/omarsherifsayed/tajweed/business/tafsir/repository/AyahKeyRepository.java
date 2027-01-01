package io.github.omarsherifsayed.tajweed.business.tafsir.repository;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Goes between an ayah's key and its place in the mushaf.
 */
@Repository
@RequiredArgsConstructor
public class AyahKeyRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The key of an ayah.
     *
     * @param surah its surah
     * @param ayah  its number there
     * @return its key, or nothing when there is no such ayah
     */
    public Optional<Integer> id(int surah, int ayah) {
        return jdbc.queryForList("select pk_id from ayah where surah_id = ? and number_in_surah = ?", Integer.class, surah, ayah)
                .stream().findFirst();
    }

    /**
     * The place of an ayah.
     *
     * @param id its key
     * @return {@code surah:ayah}
     */
    public String place(short id) {
        return jdbc.queryForObject("select surah_id || ':' || number_in_surah from ayah where pk_id = ?", String.class, id);
    }
}
