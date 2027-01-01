package io.github.omarsherifsayed.tajweed.business.meaning.service.impl;

import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryManifest;
import io.github.omarsherifsayed.tajweed.business.meaning.scheduler.EntryAyahImport;
import io.github.omarsherifsayed.tajweed.business.meaning.scheduler.WordMeaningManifest;
import io.github.omarsherifsayed.tajweed.business.meaning.scheduler.WordMeaningSync;
import io.github.omarsherifsayed.tajweed.business.meaning.schema.response.DtoAyahMeanings;
import io.github.omarsherifsayed.tajweed.business.meaning.schema.response.DtoMeaningBook;
import io.github.omarsherifsayed.tajweed.business.meaning.schema.response.DtoWordMeaning;
import io.github.omarsherifsayed.tajweed.business.meaning.service.AyahMeaningRetrievalService;
import io.github.omarsherifsayed.tajweed.business.quran.entity.Ayah;
import io.github.omarsherifsayed.tajweed.business.quran.repository.AyahRepository;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads {@code ayah_word_meaning}, and the entries of the dictionary placed in {@code dictionary_entry_ayah}. The texts are given
 * as stored; QuranEnc's is only cut at its line ends and at the first colon of a line, where it separates a word from its meaning.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AyahMeaningRetrievalServiceImpl implements AyahMeaningRetrievalService {

    /** The books. */
    private static final WordMeaningManifest BOOKS = WordMeaningManifest.read();

    /** QuranEnc, as it asks to be credited, with the terms it gave. */
    private static final DtoCredit QURANENC = new DtoCredit("QuranEnc.com", BOOKS.quranEnc().url(),
            "Free to use, unchanged and free of charge, with the source named (IslamHouse, 2026-12-05)");

    /** The source of the dictionary's books. */
    private static final DtoCredit DICTIONARY = dictionary();

    /** The database. */
    private final JdbcTemplate jdbc;

    /** Reads the ayahs. */
    private final AyahRepository ayahRepository;

    /**
     * {@inheritDoc}
     *
     * @return {@code true} when both were read well last time
     */
    @Override
    public boolean isLoaded() {
        Integer read = jdbc.queryForObject("select count(*) from content_sync where code in (?, ?) and status = 'OK'",
                Integer.class, WordMeaningSync.CODE, EntryAyahImport.CODE);
        return read != null && read == 2;
    }

    /**
     * {@inheritDoc}
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @return the books that explain a word of it
     */
    @Override
    public DtoAyahMeanings getAyahMeanings(int surah, int ayah) {
        Ayah found = ayahRepository.findBySurahIdAndNumberInSurah((short) surah, (short) ayah)
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_AYAH));
        List<DtoMeaningBook> books = new ArrayList<>();
        jdbc.query("select m.text, s.sync_token from ayah_word_meaning m left join content_sync s on s.code = ? "
                + "where m.ayah_id = ?", rs -> {
                    boolean reviewed = BOOKS.quranEnc().sha256().equals(rs.getString(2));
                    books.add(new DtoMeaningBook(BOOKS.quranEnc().code(), BOOKS.quranEnc().title(), null,
                            reviewed ? BOOKS.quranEnc().version() : null, QURANENC, lines(rs.getString(1))));
                }, WordMeaningSync.CODE, found.getId());
        List<DtoWordMeaning> entries = new ArrayList<>();
        String[] book = new String[2];
        jdbc.query("select d.title, d.author, e.head, e.text, e.source_number from dictionary_entry_ayah a "
                + "join dictionary_entry e on e.pk_id = a.entry_id join dictionary d on d.pk_id = e.dictionary_id "
                + "where a.ayah_id = ? order by e.position", rs -> {
                    book[0] = rs.getString(1);
                    book[1] = rs.getString(2);
                    entries.add(new DtoWordMeaning(rs.getString(3), rs.getString(4), rs.getInt(5)));
                }, found.getId());
        if (!entries.isEmpty()) {
            books.add(new DtoMeaningBook(BOOKS.entries().dictionary(), book[0], book[1], null, DICTIONARY, entries));
        }
        return new DtoAyahMeanings(books);
    }

    /**
     * The words of QuranEnc's text for an ayah: one on each line, a colon between it and its meaning.
     *
     * @param text the text as received
     * @return the words
     */
    private static List<DtoWordMeaning> lines(String text) {
        return text.lines().map(String::strip).filter(l -> !l.isEmpty()).map(l -> {
            int colon = l.indexOf(':');
            return new DtoWordMeaning(colon < 0 ? "" : l.substring(0, colon).strip(), l.substring(colon + 1).strip(), null);
        }).toList();
    }

    /**
     * The credit of the dictionary's files.
     *
     * @return the credit
     */
    private static DtoCredit dictionary() {
        DictionaryManifest.Source source = DictionaryManifest.read().source();
        return new DtoCredit(source.name(), source.url(), source.licence());
    }
}
