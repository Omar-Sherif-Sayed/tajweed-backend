package io.github.omarsherifsayed.tajweed.business.hadith.controller;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithPage;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBooks;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollections;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanations;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithNameLists;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithSearch;
import io.github.omarsherifsayed.tajweed.business.hadith.service.HadithCollectionRetrievalService;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
 * {@code /v1/hadith-collections} — the hadith collections (F13): sunnah.com's, each text in every language stored with every
 * grade and the scholar who gave it, and after them the books of their own editions (Malik's Muwatta, al-Darimi), in Arabic and
 * without a grade; the books of a collection, and the hadiths of a book.
 *
 * <p>An unknown collection answers {@code 404 NOT_FOUND_HADITH_COLLECTION}, an unknown book
 * {@code 404 NOT_FOUND_HADITH_BOOK}, a hadith no book explains {@code 404 NOT_FOUND_HADITH}. The content is refreshed from sunnah.com at most daily, so it is cached for a day.
 */
@Tag(name = "Hadith collections", description = "The collections, sunnah.com's and others: books, hadiths, grades, translations.")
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
    @Operation(summary = "The hadith collections stored: sunnah.com's in its order, then the books of their own editions")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoHadithCollections>> getCollections(Locale locale) {
        return ok(locale, service.getCollections());
    }

    /**
     * Searches the collections.
     *
     * @param q          words in Arabic or in English, or a hadith's number
     * @param collection the collection searched in; none for all
     * @param book       the number of its book searched in; none for all
     * @param page       the page, from 0
     * @param size       hadiths a page, 1 to 50
     * @param locale     the request's language
     * @return {@code 200} with one page
     */
    @Operation(summary = "Search the hadiths of every collection, of one, or of one of its books")
    @GetMapping(path = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoHadithSearch>> search(
            @Parameter(description = "Words in Arabic or in English, with or without tashkeel, or a hadith's number")
            @RequestParam @NotBlank @Size(max = 200) String q,
            @Parameter(description = "The collection searched in; none for all")
            @RequestParam(required = false) @Size(max = 40) String collection,
            @Parameter(description = "The number of its book searched in; none for all")
            @RequestParam(required = false) @Size(max = 20) String book,
            @RequestParam(defaultValue = "0") @Min(0) @Max(5000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size, Locale locale) {
        return ok(locale, service.search(q, collection, book, page, size));
    }

    /**
     * The Names of Allah as two hadiths list them.
     *
     * @param locale the request's language
     * @return {@code 200} with the lists, each with its hadith whole and its grades
     */
    @Operation(summary = "The Names of Allah as the narrations of al-Tirmidhi and Ibn Majah list them")
    @GetMapping(path = "/names-of-allah", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoHadithNameLists>> getNameLists(Locale locale) {
        return ok(locale, service.getNameLists());
    }

    /**
     * What the books say of a hadith.
     *
     * @param id     the key a hadith gives as {@code explained}
     * @param locale the request's language
     * @return {@code 200} with the explanations, each book apart
     */
    @Operation(summary = "The explanations of a hadith: HadeethEnc's short one, and the scholars' commentaries on its book")
    @GetMapping(path = "/explanations/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoHadithExplanations>> getExplanations(@PathVariable @Min(1) int id, Locale locale) {
        return ok(locale, service.getExplanations(id, locale));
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
    @Operation(summary = "One page of the hadiths of a book, every text with its grades and its source")
    @GetMapping(path = "/{name}/books/{book}/hadiths", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoCollectionHadithPage>> getHadiths(
            @PathVariable String name, @PathVariable String book, @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size, Locale locale) {
        return ok(locale, service.getHadiths(name, book, page, size));
    }

    /**
     * A successful answer, kept but asked about each time: a collection can be added or synced without a new version.
     *
     * @param locale the request's language
     * @param data   the answer's data
     * @param <T>    its type
     * @return {@code 200}, varying with the language
     */
    private <T> ResponseEntity<BaseResponse<T>> ok(Locale locale, T data) {
        return ResponseEntity.ok()
                .cacheControl(HttpCaching.REVISED)
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"), data));
    }
}
