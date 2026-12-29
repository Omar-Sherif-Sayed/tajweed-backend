package io.github.omarsherifsayed.tajweed.business.adhkar.service;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapter;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapters;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarSearch;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarVirtues;

/**
 * Reads «حصن المسلم» as the import stored it: its parts, the adhkar of a part with their footnotes, Quran passages
 * (from the Tanzil text), counts and sunnah.com links, and the virtues it states.
 */
public interface AdhkarRetrievalService {

    /**
     * The parts of the book.
     *
     * @return the preface, «فضل الذكر» and the 132 chapters, in order
     */
    DtoAdhkarChapters getChapters();

    /**
     * One part with its adhkar.
     *
     * @param number -1 the preface, 0 «فضل الذكر», 1 – 132 a chapter
     * @return the part
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_ADHKAR_CHAPTER}
     */
    DtoAdhkarChapter getChapter(int number);

    /**
     * The virtues the book states.
     *
     * @return the 52 virtues, in order
     */
    DtoAdhkarVirtues getVirtues();

    /**
     * Searches the texts of the books of one kind, or of every kind; «حصن المسلم» is of the kind {@code ADHKAR}.
     *
     * @param query words, with or without tashkeel
     * @param kind  the kind of the books, as in {@code dua_book.kind}, or {@code null} for every book
     * @param book  the code of the book searched in, or {@code null} for all
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the page
     */
    DtoAdhkarSearch search(String query, String kind, String book, int page, int size);
}
