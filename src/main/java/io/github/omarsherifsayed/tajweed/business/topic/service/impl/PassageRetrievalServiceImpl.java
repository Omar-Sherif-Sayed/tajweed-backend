package io.github.omarsherifsayed.tajweed.business.topic.service.impl;

import io.github.omarsherifsayed.tajweed.business.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.text.repository.QuranTextRepository;
import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoPassageAyah;
import io.github.omarsherifsayed.tajweed.business.topic.repository.PassageTafsirRepository;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.github.omarsherifsayed.tajweed.business.topic.service.PassageRetrievalService;
import io.github.omarsherifsayed.tajweed.business.topic.text.ExplanationWords;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the passages from the tables of the Quran and of the tafsirs.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PassageRetrievalServiceImpl implements PassageRetrievalService {

    /** Reads the ayahs. */
    private final QuranTextRepository quran;

    /** Reads the explanations. */
    private final PassageTafsirRepository tafsirs;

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
        List<DtoPassageAyah> ayahs = quran.ayahs(surah, from, to).stream().map(a -> new DtoPassageAyah(a.number(),
                a.basmalaWords() > 0 ? BookTexts.words(a.text(), a.basmalaWords() + 1, null) : a.text(), true, true)).toList();
        if (from < 1 || to < from || ayahs.size() != to - from + 1) {
            throw new BaseException(ErrorCode.NOT_FOUND_AYAH);
        }
        Map<String, String> tafsir = new LinkedHashMap<>();
        if (explained) {
            tafsirs.texts(MUYASSAR, surah, from, to).forEach(x -> tafsir.putIfAbsent(ExplanationWords.letters(x), x));
        }
        return new DtoTopicPassage(surah, quran.surahName(surah), from, to, ayahs, List.copyOf(tafsir.values()));
    }

    /**
     * {@inheritDoc}
     *
     * @return its Arabic name, or {@code null}
     */
    @Override
    public String getTafsirName() {
        return tafsirs.name(MUYASSAR).orElse(null);
    }
}
