package io.github.omarsherifsayed.tajweed.business.dictionary.controller;

import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTerm;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTerms;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.DictionaryRetrievalService;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.TermRetrievalService;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
 * {@code /v1/terms} — the encyclopedia of terms: each term as every scholar defined it, gathered from the dictionary's books
 * of terms (F52). An unknown term answers {@code 404 NOT_FOUND_DICTIONARY_ENTRY}.
 */
@Tag(name = "Terms", description = "The terms of the sciences, each as the classical books define it, by the year their authors died.")
@RestController
@RequestMapping("/v1/terms")
@RequiredArgsConstructor
public class TermRetrievalController {

    /** Reads the terms. */
    private final TermRetrievalService service;

    /** Tells whether the books are there. */
    private final DictionaryRetrievalService dictionary;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * One page of the terms.
     *
     * @param q      a term or a part of it
     * @param letter the first letter
     * @param page   the page, from 0
     * @param size   the terms a page, 1 to 200
     * @param locale the request's language (for the message)
     * @return {@code 200} with the terms
     */
    @Operation(summary = "The terms: those that answer a search, those of a letter, or all, the ones in most books first")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoTerms>> getTerms(
            @Parameter(description = "A term or a part of it, with or without tashkeel") @RequestParam(required = false) @Size(max = 100) String q,
            @Parameter(description = "The first letter, without the article") @RequestParam(required = false)
            @Pattern(regexp = "[ابتثجحخدذرزسشصضطظعغفقكلمنهوي]") String letter,
            @RequestParam(defaultValue = "0") @Min(0) @Max(5000) int page,
            @RequestParam(defaultValue = "60") @Min(1) @Max(200) int size, Locale locale) {
        return ok(locale, service.getTerms(q, letter, page, size));
    }

    /**
     * One term.
     *
     * @param slug   its name in the addresses
     * @param locale the request's language
     * @return {@code 200} with the term
     */
    @Operation(summary = "One term with what every book says of it, whole")
    @GetMapping(path = "/{slug}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoTerm>> getTerm(@PathVariable @Size(max = 150) String slug, Locale locale) {
        return ok(locale, service.getTerm(slug));
    }

    /**
     * A successful answer, kept once the books are all there.
     *
     * @param locale the request's language
     * @param data   the answer's data
     * @param <T>    its type
     * @return {@code 200}, varying with the language
     */
    private <T> ResponseEntity<BaseResponse<T>> ok(Locale locale, T data) {
        return ResponseEntity.ok()
                .cacheControl(dictionary.isLoaded() ? HttpCaching.CHECKED_DAILY : CacheControl.noStore())
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"), data));
    }
}
