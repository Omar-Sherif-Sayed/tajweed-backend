package io.github.omarsherifsayed.tajweed.business.hadith.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * sunnah.com's API ({@code https://api.sunnah.com/v1}, the key in the {@code X-API-Key} header — set by
 * {@link SunnahComClientConfig}, never by a caller). Every list is a page: {@code {data, total, limit, previous, next}},
 * at most 100 items. Every answer is returned as received — a string — so nothing is changed by a conversion.
 */
@HttpExchange(accept = "application/json")
public interface SunnahComClient {

    /**
     * One page of the collections.
     *
     * @param limit items per page (at most 100)
     * @param page  the page, from 1
     * @return {@code data}: {@code {name, hasBooks, hasChapters, collection: [{lang, title, shortIntro}], totalHadith,
     *         totalAvailableHadith}}
     */
    @GetExchange("/collections")
    String collections(@RequestParam("limit") int limit, @RequestParam("page") int page);

    /**
     * One page of the books of a collection.
     *
     * @param collection the collection's name
     * @param limit      items per page
     * @param page       the page, from 1
     * @return {@code data}: {@code {bookNumber, book: [{lang, name}], hadithStartNumber, hadithEndNumber,
     *         numberOfHadith}}
     */
    @GetExchange("/collections/{collection}/books")
    String books(@PathVariable("collection") String collection, @RequestParam("limit") int limit,
                 @RequestParam("page") int page);

    /**
     * One page of the chapters of a book.
     *
     * @param collection the collection's name
     * @param book       the book's number
     * @param limit      items per page
     * @param page       the page, from 1
     * @return {@code data}: {@code {bookNumber, chapterId, chapter: [{lang, chapterNumber, chapterTitle, intro,
     *         ending}]}}
     */
    @GetExchange("/collections/{collection}/books/{book}/chapters")
    String chapters(@PathVariable("collection") String collection, @PathVariable("book") String book,
                    @RequestParam("limit") int limit, @RequestParam("page") int page);

    /**
     * One page of the hadiths of a book.
     *
     * @param collection the collection's name
     * @param book       the book's number
     * @param limit      items per page
     * @param page       the page, from 1
     * @return {@code data}: {@code {collection, bookNumber, chapterId, hadithNumber, hadith: [{lang, chapterNumber,
     *         chapterTitle, urn, body, grades: [{graded_by, grade}]}]}}
     */
    @GetExchange("/collections/{collection}/books/{book}/hadiths")
    String hadiths(@PathVariable("collection") String collection, @PathVariable("book") String book,
                   @RequestParam("limit") int limit, @RequestParam("page") int page);
}
