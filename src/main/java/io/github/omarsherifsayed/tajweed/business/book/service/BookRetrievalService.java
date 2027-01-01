package io.github.omarsherifsayed.tajweed.business.book.service;

import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookChapter;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSearch;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBooks;

/**
 * Reads the books as the imports stored them: duas, ruqyah, adhkar, virtues, the Names of Allah and knowledge; and searches them,
 * «حصن المسلم» among them.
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

    /**
     * Searches the texts of the books of one kind, or of every kind; «حصن المسلم» is of the kind {@code ADHKAR}.
     *
     * @param query words, with or without tashkeel
     * @param kind  the kind of the books, as in {@code book.kind}, or {@code null} for every book
     * @param book  the code of the book searched in, or {@code null} for all
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the page
     */
    DtoBookSearch search(String query, String kind, String book, int page, int size);
}
