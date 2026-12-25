package io.github.omarsherifsayed.tajweed.business.dictionary.controller;

import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoAyahRoots;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoEntryAyahs;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.WordRootRetrievalService;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
 * Between the Quran and the dictionary (F52): the words of an ayah with their roots, and the ayahs of an entry's roots.
 *
 * <p>An unknown ayah answers {@code 404 NOT_FOUND_AYAH}; an unknown entry, {@code 404 NOT_FOUND_DICTIONARY_ENTRY}. As the
 * roots are read into a running database, an answer is not kept until they and the books are all there.
 */
@Tag(name = "Dictionary")
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class WordRootRetrievalController {

    /** Reads the roots. */
    private final WordRootRetrievalService service;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * The words of an ayah that lead to the dictionary.
     *
     * @param surahNumber the surah, 1 to 114
     * @param ayahNumber  the ayah
     * @param locale      the request's language (for the message)
     * @return {@code 200} with the words
     */
    @Operation(summary = "The words of an ayah whose root is in the dictionary, each with the entry to open")
    @GetMapping(path = "/surahs/{surahNumber}/ayahs/{ayahNumber}/roots", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoAyahRoots>> getAyahRoots(@PathVariable @Min(1) @Max(114) int surahNumber,
                                                                   @PathVariable @Min(1) @Max(286) int ayahNumber,
                                                                   Locale locale) {
        return ok(locale, service.getAyahRoots(surahNumber, ayahNumber));
    }

    /**
     * The ayahs of an entry's roots.
     *
     * @param dictionary the book's code
     * @param number     the entry's number
     * @param page       the page, from 0
     * @param size       ayahs a page, 1 to 50
     * @param locale     the request's language (for the message)
     * @return {@code 200} with the ayahs
     */
    @Operation(summary = "The ayahs that have a word of an entry's roots, in the order of the mushaf")
    @GetMapping(path = "/dictionaries/{dictionary}/entries/{number}/ayahs", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoEntryAyahs>> getEntryAyahs(
            @PathVariable String dictionary, @PathVariable int number,
            @RequestParam(defaultValue = "0") @Min(0) @Max(5000) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size, Locale locale) {
        return ok(locale, service.getEntryAyahs(dictionary, number, page, size));
    }

    /**
     * A successful answer, kept an hour once everything is there.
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
