package io.github.omarsherifsayed.tajweed.business.dictionary.service.impl;

import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.WordRootImport;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.WordRootManifest;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoAyahRoots;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryLink;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoEntryAyahs;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoWordRoot;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.DictionaryRetrievalService;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.WordRootRetrievalService;
import io.github.omarsherifsayed.tajweed.business.quran.entity.Ayah;
import io.github.omarsherifsayed.tajweed.business.quran.mapper.QuranMapper;
import io.github.omarsherifsayed.tajweed.business.quran.repository.AyahRepository;
import io.github.omarsherifsayed.tajweed.business.quran.schema.response.DtoSearchHit;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.source.service.ContentSourceRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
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

    /** The database. */
    private final JdbcTemplate jdbc;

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
        return dictionaryRetrievalService.isLoaded() && Boolean.TRUE.equals(jdbc.queryForObject("select exists (select 1 "
                + "from content_sync where code = ? and status = 'OK')", Boolean.class, WordRootImport.CODE));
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
        List<DtoWordRoot> words = jdbc.query("with wanted as (select word, root from ayah_word_root where ayah_id = ?), "
                + "first as (select distinct on (r.root) r.root, d.code, e.source_number, e.head from dictionary_entry_root r "
                + "join dictionary_entry e on e.pk_id = r.entry_id join dictionary d on d.pk_id = e.dictionary_id "
                + "where r.root in (select root from wanted) "
                + "order by r.root, d.code <> ?, d.position, e.is_section, e.root_inferred, e.position) "
                + "select w.word, w.root, f.code, f.source_number, f.head from wanted w join first f on f.root = w.root "
                + "order by w.word, w.root", (rs, n) -> new DtoWordRoot(rs.getInt(1), rs.getString(2),
                        new DtoDictionaryLink(rs.getString(3), rs.getInt(4), rs.getString(5))),
                found.getId(), QURAN_BOOK);
        return new DtoAyahRoots(words, CREDIT);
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
        List<Integer> entry = jdbc.queryForList("select e.pk_id from dictionary_entry e join dictionary d "
                + "on d.pk_id = e.dictionary_id where d.code = ? and e.source_number = ?", Integer.class, dictionary, number);
        if (entry.isEmpty()) {
            throw new BaseException(ErrorCode.NOT_FOUND_DICTIONARY_ENTRY);
        }
        String places = "from (select distinct ayah_id, word from ayah_word_root where root in (select root "
                + "from dictionary_entry_root where entry_id = ?)) p ";
        int[] counts = jdbc.queryForObject("select count(distinct ayah_id), count(*) " + places,
                (rs, n) -> new int[] {rs.getInt(1), rs.getInt(2)}, entry.getFirst());
        Map<Integer, List<Integer>> words = new LinkedHashMap<>();
        jdbc.query("select ayah_id, string_agg(word::text, ',' order by word) " + places
                + "group by ayah_id order by ayah_id limit ? offset ?", rs -> {
                    words.put(rs.getInt(1), Stream.of(rs.getString(2).split(",")).map(Integer::valueOf).toList());
                }, entry.getFirst(), size, (long) page * size);
        Map<Integer, Ayah> ayahs = ayahRepository.findAllById(words.keySet()).stream()
                .collect(Collectors.toMap(Ayah::getId, Function.identity()));
        List<DtoSearchHit> hits = words.entrySet().stream()
                .map(w -> new DtoSearchHit(QuranMapper.toDto(ayahs.get(w.getKey())), w.getValue())).toList();
        return new DtoEntryAyahs(counts[0], counts[1], page, size, hits,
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
