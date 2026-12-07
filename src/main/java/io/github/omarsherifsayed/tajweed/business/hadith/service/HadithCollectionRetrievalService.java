package io.github.omarsherifsayed.tajweed.business.hadith.service;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithPage;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBooks;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollections;

/**
 * Reads sunnah.com's hadith collections as the sync stored them. Every text is given in every language stored, so a
 * client shows the Arabic and, beside it, the translation it wants.
 */
public interface HadithCollectionRetrievalService {

    /**
     * The collections that have hadiths stored.
     *
     * @return the collections, in sunnah.com's order
     */
    DtoHadithCollections getCollections();

    /**
     * The books of a collection.
     *
     * @param name the collection's name
     * @return its books
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_HADITH_COLLECTION}
     */
    DtoHadithBooks getBooks(String name);

    /**
     * One page of the hadiths of a book.
     *
     * @param name the collection's name
     * @param book the book's number
     * @param page the page, from 0
     * @param size the page's size
     * @return the page
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_HADITH_COLLECTION},
     *                                                                         {@code NOT_FOUND_HADITH_BOOK}
     */
    DtoCollectionHadithPage getHadiths(String name, String book, int page, int size);
}
