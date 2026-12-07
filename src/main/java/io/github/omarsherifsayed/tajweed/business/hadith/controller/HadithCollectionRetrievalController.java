package io.github.omarsherifsayed.tajweed.business.hadith.controller;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithPage;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBooks;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollections;
import io.github.omarsherifsayed.tajweed.business.hadith.service.HadithCollectionRetrievalService;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /v1/hadith-collections} — sunnah.com's hadith collections (F13): the collections, the books of one, and the
 * hadiths of a book, each text in every language stored with every grade and the scholar who gave it.
 *
 * <p>An unknown collection answers {@code 404 NOT_FOUND_HADITH_COLLECTION}, an unknown book
 * {@code 404 NOT_FOUND_HADITH_BOOK}. The content is refreshed from sunnah.com at most daily, so it is cached for a day.
 */
@Tag(name = "Hadith collections", description = "sunnah.com's collections: books, hadiths, grades, translations.")
@RestController
@RequestMapping("/v1/hadith-collections")
@RequiredArgsConstructor
public class HadithCollectionRetrievalController {

    /** Builds the answers. */
    private final HadithCollectionRetrievalService service;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * Every collection stored.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the collections and the credit
     */
    @Operation(summary = "sunnah.com's hadith collections that have hadiths stored, in sunnah.com's order")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoHadithCollections>> getCollections(Locale locale) {
        return ok(locale, service.getCollections());
    }

    /**
     * The books of a collection.
     *
     * @param name   the collection's name ({@code bukhari})
     * @param locale the request's language
     * @return {@code 200} with the books
     */
    @Operation(summary = "The books of a hadith collection")
    @GetMapping(path = "/{name}/books", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoHadithBooks>> getBooks(@PathVariable String name, Locale locale) {
        return ok(locale, service.getBooks(name));
    }

    /**
     * One page of the hadiths of a book.
     *
     * @param name   the collection's name
     * @param book   the book's number
     * @param page   the page, from 0
     * @param size   the page's size, 1 to 100
     * @param locale the request's language
     * @return {@code 200} with one page
     */
    @Operation(summary = "One page of the hadiths of a book, every text with its grades and its page on sunnah.com")
    @GetMapping(path = "/{name}/books/{book}/hadiths", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoCollectionHadithPage>> getHadiths(
            @PathVariable String name, @PathVariable String book, @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size, Locale locale) {
        return ok(locale, service.getHadiths(name, book, page, size));
    }

    /**
     * A successful answer, cached for a day.
     *
     * @param locale the request's language
     * @param data   the answer's data
     * @param <T>    its type
     * @return {@code 200}, varying with the language
     */
    private <T> ResponseEntity<BaseResponse<T>> ok(Locale locale, T data) {
        return ResponseEntity.ok()
                .cacheControl(HttpCaching.CONTENT)
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"), data));
    }
}
