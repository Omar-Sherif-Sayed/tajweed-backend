package io.github.omarsherifsayed.tajweed.business.dictionary.controller;

import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaries;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryEntry;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryRoots;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionarySearch;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.DictionaryRetrievalService;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /v1/dictionaries} — the Arabic dictionary (F52): its books, one search, one entry whole, the roots by letter.
 *
 * <p>An unknown entry or book answers {@code 404 NOT_FOUND_DICTIONARY_ENTRY}; a search without an Arabic letter,
 * {@code 400 INVALID_REQUEST}. The books are read into a running database, so an answer is kept an hour and not a day,
 * and not at all until every book is there: «no books yet» must not stay in a browser after they arrive.
 */
@Tag(name = "Dictionary", description = "Classical Arabic dictionaries: search by root, word or sentence; the texts "
        + "as the books have them, with volume and page.")
@RestController
@RequestMapping("/v1/dictionaries")
@RequiredArgsConstructor
public class DictionaryRetrievalController {

    /** Reads the dictionary. */
    private final DictionaryRetrievalService service;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * The books.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the books
     */
    @Operation(summary = "The books of the dictionary, and the project their files come from")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoDictionaries>> getDictionaries(Locale locale) {
        return ok(locale, service.getDictionaries());
    }

    /**
     * Searches the books.
     *
     * @param q            a root, a word or a sentence
     * @param dictionaries the codes of the chosen books; none for all
     * @param page         the page, from 0
     * @param size         results a page, 1 to 50
     * @param locale       the request's language
     * @return {@code 200} with the results
     */
    @Operation(summary = "Search the dictionary: a root, a word or a sentence, with or without tashkeel")
    @GetMapping(path = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoDictionarySearch>> search(
            @Parameter(description = "A root, a word or a sentence, with or without tashkeel")
            @RequestParam @NotBlank @Size(max = 200) String q,
            @Parameter(description = "The codes of the chosen books, separated by commas; none for all")
            @RequestParam(defaultValue = "") @Size(max = 60) List<String> dictionaries,
            @RequestParam(defaultValue = "0") @Min(0) @Max(5000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size,
            Locale locale) {
        return ok(locale, service.search(q, dictionaries, page, size));
    }

    /**
     * The roots of a letter.
     *
     * @param letter     the first letter
     * @param dictionary the code of one book, or none for all
     * @param locale     the request's language
     * @return {@code 200} with the roots
     */
    @Operation(summary = "The roots that begin with a letter, each with its first entry")
    @GetMapping(path = "/roots", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoDictionaryRoots>> getRoots(
            @RequestParam @Pattern(regexp = "[أبتثجحخدذرزسشصضطظعغفقكلمنهوي]") String letter,
            @RequestParam(required = false) @Size(max = 30) String dictionary, Locale locale) {
        return ok(locale, service.getRoots(letter, dictionary));
    }

    /**
     * One entry, whole.
     *
     * @param dictionary the book's code
     * @param number     the entry's number
     * @param q          the search it was opened from, to mark its places
     * @param locale     the request's language
     * @return {@code 200} with the entry
     */
    @Operation(summary = "One entry of a book, whole, with its neighbours and the entries of the same root")
    @GetMapping(path = "/{dictionary}/entries/{number}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoDictionaryEntry>> getEntry(
            @PathVariable String dictionary, @PathVariable int number,
            @Parameter(description = "The search the entry was opened from: its places are given in «marks»")
            @RequestParam(required = false) @Size(max = 200) String q, Locale locale) {
        return ok(locale, service.getEntry(dictionary, number, q));
    }

    /**
     * A successful answer, kept an hour once the books are all there.
     *
     * @param locale the request's language
     * @param data   the answer's data
     * @param <T>    its type
     * @return {@code 200}, varying with the language
     */
    private <T> ResponseEntity<BaseResponse<T>> ok(Locale locale, T data) {
        return ResponseEntity.ok()
                .cacheControl(service.isLoaded() ? HttpCaching.CHECKED_DAILY : CacheControl.noStore())
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"), data));
    }
}
