package io.github.omarsherifsayed.tajweed.business.dictionary.service.impl;

import io.github.omarsherifsayed.tajweed.business.dictionary.repository.DictionaryRepository;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryImport;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryManifest;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaries;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryCount;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryEntry;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryHit;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryRoot;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryRoots;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionarySearch;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTextRange;
import io.github.omarsherifsayed.tajweed.business.dictionary.search.DictionaryWords;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.DictionaryRetrievalService;
import io.github.omarsherifsayed.tajweed.business.source.repository.SyncStateRepository;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the tables of V1_8_0. A search asks the root list and the index of the words ({@link DictionaryWords}); each
 * entry counts once, at its best place. The texts are never changed: a snippet is cut between two words, and the places
 * found are given beside it.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DictionaryRetrievalServiceImpl implements DictionaryRetrievalService {

    /** The project the files come from. */
    private static final DtoCredit CREDIT = credit();

    /** The words shown before the first place found. */
    private static final int WORDS_BEFORE = 10;

    /** The words shown after it. */
    private static final int WORDS_AFTER = 30;

    /** How many of the roots a word may come from stand before the other places in the texts. */
    private static final int RAISED_ROOTS = 3;

    /** Reads the books. */
    private final DictionaryRepository repository;

    /** Tells whether the books are there. */
    private final SyncStateRepository syncs;

    /**
     * {@inheritDoc}
     *
     * @return {@code true} when the last import ended well
     */
    @Override
    public boolean isLoaded() {
        return syncs.endedWell(DictionaryImport.CODE);
    }

    /**
     * {@inheritDoc}
     *
     * @return the books
     */
    @Override
    public DtoDictionaries getDictionaries() {
        return new DtoDictionaries(repository.books(), CREDIT);
    }

    /**
     * {@inheritDoc}
     *
     * @param q            what was typed
     * @param dictionaries the chosen books
     * @param page         the page
     * @param size         results a page
     * @return the results
     */
    @Override
    public DtoDictionarySearch search(String q, List<String> dictionaries, int page, int size) {
        List<String> forms = DictionaryWords.forms(q);
        if (forms.isEmpty()) {
            throw new BaseException(ErrorCode.INVALID_REQUEST);
        }
        DictionaryRepository.Sought sought = new DictionaryRepository.Sought(DictionaryWords.roots(q), DictionaryWords.headQuery(forms),
                DictionaryWords.textQuery(forms, true), forms.size() > 1 ? DictionaryWords.textQuery(forms, false) : null);
        List<DtoDictionaryCount> counts = repository.counts(sought);
        int total = counts.stream().filter(c -> dictionaries.isEmpty() || dictionaries.contains(c.dictionary()))
                .mapToInt(DtoDictionaryCount::count).sum();
        List<DtoDictionaryHit> results = repository.hits(sought,
                new DictionaryRepository.Likely(DictionaryWords.likelyRoots(q), forms.getFirst(), RAISED_ROOTS), dictionaries, page, size)
                .stream().map(h -> hit(h, forms)).toList();
        return new DtoDictionarySearch(total, page, size, counts, results);
    }

    /**
     * {@inheritDoc}
     *
     * @param dictionary the book's code
     * @param number     the entry's number
     * @param q          the search it was opened from, or {@code null}
     * @return the entry
     */
    @Override
    public DtoDictionaryEntry getEntry(String dictionary, int number, String q) {
        DictionaryRepository.Entry e = repository.entry(dictionary, number)
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_DICTIONARY_ENTRY));
        List<DictionaryWords.Word> words = q == null ? List.of() : DictionaryWords.of(e.text());
        return new DtoDictionaryEntry(e.book(), number, e.head(), e.roots(), e.rootInferred(), e.section(), e.volume(), e.page(), e.chapter(),
                e.text(), marks(words, q == null ? List.of() : DictionaryWords.forms(q), 0, e.text().length()),
                repository.at(dictionary, e.position() - 1).orElse(null), repository.at(dictionary, e.position() + 1).orElse(null),
                repository.sameRoot(dictionary, number));
    }

    /**
     * {@inheritDoc}
     *
     * @param letter     the first letter
     * @param dictionary the book's code, or {@code null}
     * @return the roots
     */
    @Override
    public DtoDictionaryRoots getRoots(String letter, String dictionary) {
        List<DtoDictionaryRoot> roots = new ArrayList<>(repository.rootsOf(letter, dictionary));
        roots.sort(Comparator.comparing(DtoDictionaryRoot::root));
        return new DtoDictionaryRoots(letter, roots);
    }

    /**
     * A result: the beginning of the text when the root or the title was found, otherwise the words around the first
     * place found.
     *
     * @param h     the entry found
     * @param forms the forms of the query
     * @return the result
     */
    private static DtoDictionaryHit hit(DictionaryRepository.Hit h, List<String> forms) {
        DtoDictionaryHit.Match match = DtoDictionaryHit.Match.values()[h.place()];
        String text = h.text();
        List<DictionaryWords.Word> words = DictionaryWords.of(text);
        List<int[]> places = DictionaryWords.find(words, forms);
        boolean fromStart = match == DtoDictionaryHit.Match.ROOT || match == DtoDictionaryHit.Match.HEAD
                || places.isEmpty();
        int first = fromStart ? 0 : Math.max(0, places.getFirst()[0] - WORDS_BEFORE);
        int last = (fromStart ? 0 : places.getFirst()[1]) + WORDS_AFTER;
        int start = first == 0 ? 0 : words.get(first).start();
        int end = last >= words.size() - 1 ? text.length() : words.get(last).end();
        return new DtoDictionaryHit(h.book(), h.number(), h.head(), h.roots(), h.rootInferred(), h.volume(), h.page(), match,
                text.substring(start, end),
                marks(words, forms, start, end), start > 0, end < text.length());
    }

    /**
     * The places of the query inside a part of a text.
     *
     * @param words the text's words
     * @param forms the forms of the query
     * @param start where the part starts
     * @param end   where it ends
     * @return the places, counted from the part's start
     */
    private static List<DtoTextRange> marks(List<DictionaryWords.Word> words, List<String> forms, int start, int end) {
        return DictionaryWords.find(words, forms).stream()
                .map(p -> new DtoTextRange(words.get(p[0]).start() - start, words.get(p[1]).end() - start))
                .filter(r -> r.start() >= 0 && r.end() <= end - start).toList();
    }

    /**
     * The project's name, address and terms, from the list of books.
     *
     * @return the credit
     */
    private static DtoCredit credit() {
        DictionaryManifest.Source source = DictionaryManifest.read().source();
        return new DtoCredit(source.name(), source.url(), source.licence());
    }
}
