package io.github.omarsherifsayed.tajweed.business.book.service;

import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBooks;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookChapter;

/**
 * Reads the books of duas, ruqyah and the Names of Allah as the import stored them.
 */
public interface BookRetrievalService {

    /**
     * The books of one kind or of every kind, each with the list of its chapters and, for the Names of Allah, the 99 Names.
     *
     * @param kind the kind of the books, or {@code null} for every book
     * @return the books, in order
     */
    DtoBooks getBooks(String kind);

    /**
     * One chapter with all it holds.
     *
     * @param code   the book's code
     * @param number the chapter's place in the book, from 1
     * @return the chapter
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_BOOK_CHAPTER}
     */
    DtoBookChapter getChapter(String code, int number);
}
