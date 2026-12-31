package io.github.omarsherifsayed.tajweed.business.hadith.service;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithPage;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBooks;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollections;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanations;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithNameLists;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithSearch;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithSearchHit;
import java.util.Locale;
import java.util.Optional;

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

    /**
     * Searches the hadiths of every collection, of one, or of one of its books.
     *
     * @param query words in Arabic or in English, with or without tashkeel, or a hadith's number
     * @param name  the collection's name, or {@code null} for all
     * @param book  the number of its book, or {@code null} for all; not looked at without a collection
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the page
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_HADITH_COLLECTION}
     */
    DtoHadithSearch search(String query, String name, String book, int page, int size);

    /**
     * The Names of Allah as al-Tirmidhi's narration and Ibn Majah's list them.
     *
     * @return the lists; one that is not stored is left out
     */
    DtoHadithNameLists getNameLists();

    /**
     * A chapter whole, for the pages that gather chapters of several books.
     *
     * @param id  its row
     * @param own whether it is of a book that is not sunnah.com's
     * @return the chapter, or empty when there is none
     */
    Optional<DtoHadithChapter> getChapter(int id, boolean own);

    /**
     * A hadith of sunnah.com's collections, whole, with its place.
     *
     * @param id its row
     * @return the hadith, or empty when there is none
     */
    Optional<DtoHadithSearchHit> getHadith(int id);

    /**
     * What the books say of a hadith, each book apart.
     *
     * @param id     its key, as the hadith gave it
     * @param locale the request's language: HadeethEnc's explanation is in it when published, the commentaries in Arabic
     * @return the explanations
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_HADITH} when there is none
     */
    DtoHadithExplanations getExplanations(int id, Locale locale);
}
