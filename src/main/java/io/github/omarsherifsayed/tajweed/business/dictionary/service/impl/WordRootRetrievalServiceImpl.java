package io.github.omarsherifsayed.tajweed.business.dictionary.service.impl;

import io.github.omarsherifsayed.tajweed.business.dictionary.repository.WordRootRepository;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.WordRootImport;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.WordRootManifest;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoAyahRoots;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoEntryAyahs;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.DictionaryRetrievalService;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.WordRootRetrievalService;
import io.github.omarsherifsayed.tajweed.business.quran.entity.Ayah;
import io.github.omarsherifsayed.tajweed.business.quran.mapper.QuranMapper;
import io.github.omarsherifsayed.tajweed.business.quran.repository.AyahRepository;
import io.github.omarsherifsayed.tajweed.business.quran.schema.response.DtoSearchHit;
import io.github.omarsherifsayed.tajweed.business.source.repository.SyncStateRepository;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.source.service.ContentSourceRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads {@code ayah_word_root} beside the dictionary's roots. The ayahs are given exactly as stored; only the places of
 * their words are added.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WordRootRetrievalServiceImpl implements WordRootRetrievalService {

    /** The source of the roots. */
    private static final DtoCredit CREDIT = credit();

    /** The book opened first for a word of the Quran: «المفردات في غريب القرآن». */
    private static final String QURAN_BOOK = "mufradat";

    /** Reads the roots. */
    private final WordRootRepository repository;

    /** Tells whether the roots are there. */
    private final SyncStateRepository syncs;

    /** Reads the ayahs. */
    private final AyahRepository ayahRepository;

    /** Tells whether the books are there. */
    private final DictionaryRetrievalService dictionaryRetrievalService;

    /** Gives the source of the ayahs' text. */
    private final ContentSourceRetrievalService contentSourceRetrievalService;

    /**
     * {@inheritDoc}
     *
     * @return {@code true} when both last imports ended well
     */
    @Override
    public boolean isLoaded() {
        return dictionaryRetrievalService.isLoaded() && syncs.endedWell(WordRootImport.CODE);
    }

    /**
     * {@inheritDoc}
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @return the words
     */
    @Override
    public DtoAyahRoots getAyahRoots(int surah, int ayah) {
        Ayah found = ayahRepository.findBySurahIdAndNumberInSurah((short) surah, (short) ayah)
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_AYAH));
        return new DtoAyahRoots(repository.words(found.getId(), QURAN_BOOK), CREDIT);
    }

    /**
     * {@inheritDoc}
     *
     * @param dictionary the book's code
     * @param number     the entry's number
     * @param page       the page, from 0
     * @param size       ayahs a page
     * @return the ayahs
     */
    @Override
    public DtoEntryAyahs getEntryAyahs(String dictionary, int number, int page, int size) {
        int entry = repository.entry(dictionary, number)
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_DICTIONARY_ENTRY));
        WordRootRepository.Count count = repository.count(entry);
        Map<Integer, List<Integer>> words = repository.ayahs(entry, page, size);
        Map<Integer, Ayah> ayahs = ayahRepository.findAllById(words.keySet()).stream()
                .collect(Collectors.toMap(Ayah::getId, Function.identity()));
        List<DtoSearchHit> hits = words.entrySet().stream()
                .map(w -> new DtoSearchHit(QuranMapper.toDto(ayahs.get(w.getKey())), w.getValue())).toList();
        return new DtoEntryAyahs(count.ayahs(), count.words(), page, size, hits,
                contentSourceRetrievalService.getSource(ContentSourceRetrievalService.QURAN_TEXT), CREDIT);
    }

    /**
     * The project's name, address and licence, from the description of its file.
     *
     * @return the credit
     */
    private static DtoCredit credit() {
        WordRootManifest source = WordRootManifest.read();
        return new DtoCredit(source.name() + " " + source.version(), source.url(), source.licence());
    }
}
