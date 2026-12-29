package io.github.omarsherifsayed.tajweed.business.topic.service.impl;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarAyah;
import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.github.omarsherifsayed.tajweed.business.topic.service.PassageRetrievalService;
import io.github.omarsherifsayed.tajweed.business.topic.text.ExplanationWords;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the passages from the tables of the Quran and of the tafsirs.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PassageRetrievalServiceImpl implements PassageRetrievalService {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * {@inheritDoc}
     *
     * @param surah     the surah
     * @param from      the first ayah
     * @param to        the last ayah
     * @param explained whether its explanation is asked for
     * @return the passage
     */
    @Override
    public DtoTopicPassage getPassage(int surah, int from, int to, boolean explained) {
        List<DtoAdhkarAyah> ayahs = jdbc.query("select number_in_surah, text_uthmani, basmala_word_count from ayah "
                + "where surah_id = ? and number_in_surah between ? and ? order by number_in_surah", (rs, n) -> new DtoAdhkarAyah(
                rs.getInt(1), rs.getInt(3) > 0 ? BookTexts.words(rs.getString(2), rs.getInt(3) + 1, null) : rs.getString(2), true, true),
                surah, from, to);
        if (from < 1 || to < from || ayahs.size() != to - from + 1) {
            throw new BaseException(ErrorCode.NOT_FOUND_AYAH);
        }
        Map<String, String> tafsir = new LinkedHashMap<>();
        if (explained) {
            jdbc.queryForList("select t.text from tafsir_text t join ayah a on a.pk_id = t.ayah_id join ayah z on z.pk_id = t.ayah_to_id "
                    + "where t.tafsir_id = ? and a.surah_id = ? and a.number_in_surah <= ? and z.number_in_surah >= ? order by t.ayah_id",
                    String.class, MUYASSAR, surah, to, from).forEach(x -> tafsir.putIfAbsent(ExplanationWords.letters(x), x));
        }
        String name = jdbc.queryForObject("select name_ar from surah where pk_id = ?", String.class, surah);
        return new DtoTopicPassage(surah, name, from, to, ayahs, List.copyOf(tafsir.values()));
    }

    /**
     * {@inheritDoc}
     *
     * @return its Arabic name, or {@code null}
     */
    @Override
    public String getTafsirName() {
        return jdbc.queryForList("select name_ar from tafsir where pk_id = ?", String.class, MUYASSAR).stream().findFirst().orElse(null);
    }
}
