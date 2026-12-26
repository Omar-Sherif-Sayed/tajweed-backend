package io.github.omarsherifsayed.tajweed.business.dua.service;

import io.github.omarsherifsayed.tajweed.business.dua.schema.response.DtoDuaBooks;
import io.github.omarsherifsayed.tajweed.business.dua.schema.response.DtoDuaChapter;

/**
 * Reads the books of duas and ruqyah as the import stored them.
 */
public interface DuaRetrievalService {

    /**
     * The books, each with the list of its chapters.
     *
     * @return the books, in order
     */
    DtoDuaBooks getBooks();

    /**
     * One chapter with all it holds.
     *
     * @param code   the book's code
     * @param number the chapter's place in the book, from 1
     * @return the chapter
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_DUA_CHAPTER}
     */
    DtoDuaChapter getChapter(String code, int number);
}
