package io.github.omarsherifsayed.tajweed.business.dictionary.service.impl;

import io.github.omarsherifsayed.tajweed.business.dictionary.repository.DictionaryRepository;
import io.github.omarsherifsayed.tajweed.business.dictionary.repository.TermRepository;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryManifest;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionary;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTerm;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTermBook;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTermEntry;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTermLetter;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTermSummary;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTerms;
import io.github.omarsherifsayed.tajweed.business.dictionary.search.TermIndex;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.TermRetrievalService;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers from the terms gathered in memory ({@link TermIndex}); the texts of one term are read from the database.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TermRetrievalServiceImpl implements TermRetrievalService {

    /** The project the files come from. */
    private static final DtoCredit CREDIT = credit();

    /** The terms. */
    private final TermIndex index;

    /** Reads the entries. */
    private final TermRepository repository;

    /** Reads the books. */
    private final DictionaryRepository dictionaries;

    /**
     * {@inheritDoc}
     *
     * @param q      what was typed
     * @param letter the first letter
     * @param page   the page
     * @param size   the terms a page
     * @return the terms
     */
    @Override
    public DtoTerms getTerms(String q, String letter, int page, int size) {
        List<TermIndex.Term> all = index.all();
        List<TermIndex.Term> asked;
        if (q != null && !q.isBlank()) {
            asked = index.search(q);
        } else if (letter != null) {
            asked = all.stream().filter(t -> t.key().startsWith(letter)).toList();
        } else {
            asked = all.stream().sorted(Comparator.comparingInt((TermIndex.Term t) -> t.entries().size()).reversed()
                    .thenComparing(TermIndex.Term::key)).toList();
        }
        Map<String, Integer> letters = new TreeMap<>();
        all.forEach(t -> letters.merge(t.key().substring(0, 1), 1, Integer::sum));
        List<String> used = all.stream().flatMap(t -> t.entries().keySet().stream()).distinct().toList();
        List<DtoDictionary> books = dictionaries.books().stream().filter(b -> used.contains(b.code()))
                .sorted(Comparator.comparingInt(DtoDictionary::deathYearHijri)).toList();
        return new DtoTerms(all.size(), asked.size(), page, size,
                letters.entrySet().stream().map(e -> new DtoTermLetter(e.getKey(), e.getValue())).toList(), books,
                asked.stream().skip((long) page * size).limit(size).map(TermRetrievalServiceImpl::summary).toList(), CREDIT);
    }

    /**
     * {@inheritDoc}
     *
     * @param slug its name in the addresses
     * @return the term
     */
    @Override
    public DtoTerm getTerm(String slug) {
        List<TermIndex.Term> all = index.all();
        String key = TermIndex.key(slug.replace('-', ' '));
        int at = 0;
        while (at < all.size() && !all.get(at).key().equals(key)) {
            at++;
        }
        if (key.isEmpty() || at == all.size()) {
            throw new BaseException(ErrorCode.NOT_FOUND_DICTIONARY_ENTRY);
        }
        TermIndex.Term term = all.get(at);
        Map<String, DtoDictionary> books = dictionaries.books().stream().collect(Collectors.toMap(DtoDictionary::code, Function.identity()));
        List<DtoTermBook> found = new ArrayList<>();
        term.entries().forEach((book, numbers) -> found.add(new DtoTermBook(books.get(book), repository.entries(book, numbers).stream()
                .map(e -> new DtoTermEntry(e.number(), e.head(), e.volume(), e.page(), e.chapter(), e.text())).toList())));
        return new DtoTerm(term.slug(), term.name(), found, at == 0 ? null : summary(all.get(at - 1)),
                at == all.size() - 1 ? null : summary(all.get(at + 1)), CREDIT);
    }

    /**
     * A term for a list.
     *
     * @param t the term
     * @return its name and its books
     */
    private static DtoTermSummary summary(TermIndex.Term t) {
        return new DtoTermSummary(t.slug(), t.name(), List.copyOf(t.entries().keySet()));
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
