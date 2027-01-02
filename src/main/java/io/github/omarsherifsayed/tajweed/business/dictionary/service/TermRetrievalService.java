package io.github.omarsherifsayed.tajweed.business.dictionary.service;

import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTerm;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTerms;

/**
 * Reads the encyclopedia of terms: each term as every scholar defined it. The texts are answered as the books have them.
 */
public interface TermRetrievalService {

    /**
     * One page of the terms: those that answer a search, those of a letter, or all of them, the ones in most books first.
     *
     * @param q      what was typed, or {@code null}
     * @param letter the first letter, or {@code null}; not read when something was typed
     * @param page   the page, from 0
     * @param size   the terms a page
     * @return the terms
     */
    DtoTerms getTerms(String q, String letter, int page, int size);

    /**
     * One term with all its entries.
     *
     * @param slug its name in the addresses
     * @return the term; {@code NOT_FOUND_DICTIONARY_ENTRY} when there is none
     */
    DtoTerm getTerm(String slug);
}
