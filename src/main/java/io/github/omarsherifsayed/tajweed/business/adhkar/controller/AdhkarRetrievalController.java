package io.github.omarsherifsayed.tajweed.business.adhkar.controller;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapter;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapters;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarVirtues;
import io.github.omarsherifsayed.tajweed.business.adhkar.service.AdhkarRetrievalService;
import io.github.omarsherifsayed.tajweed.business.book.HisnBook;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSearch;
import io.github.omarsherifsayed.tajweed.business.book.service.BookRetrievalService;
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
 * {@code /v1/adhkar} — «حصن المسلم» (F12): its parts, the adhkar of a part, and the virtues it states (F29);
 * and the search in it and in the other books of adhkar.
 *
 * <p>An unknown part answers {@code 404 NOT_FOUND_ADHKAR_CHAPTER}. The book does not change, so the answers are cached
 * like the rest of the content.
 */
@Tag(name = "Adhkar", description = "Hisn al-Muslim: chapters, adhkar with footnotes, counts and sources, virtues.")
@RestController
@RequestMapping("/v1/adhkar")
@RequiredArgsConstructor
public class AdhkarRetrievalController {

    /** Builds the answers. */
    private final AdhkarRetrievalService service;

    /** Searches the texts of the books. */
    private final BookRetrievalService books;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * The parts of the book.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the parts and the book's sources
     */
    @Operation(summary = "The parts of Hisn al-Muslim: -1 the preface, 0 «فضل الذكر», 1 – 132 its chapters")
    @GetMapping(path = "/chapters", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoAdhkarChapters>> getChapters(Locale locale) {
        return ok(locale, HttpCaching.CONTENT, service.getChapters());
    }

    /**
     * One part with its adhkar.
     *
     * @param number the part's number
     * @param locale the request's language
     * @return {@code 200} with the part
     */
    @Operation(summary = "One part of Hisn al-Muslim with its adhkar, footnotes, Quran passages, counts and sources")
    @GetMapping(path = "/chapters/{number}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoAdhkarChapter>> getChapter(@PathVariable int number, Locale locale) {
        return ok(locale, HttpCaching.CONTENT, service.getChapter(number));
    }

    /**
     * The virtues the book states.
     *
     * @param locale the request's language
     * @return {@code 200} with the virtues
     */
    @Operation(summary = "The virtues stated by Hisn al-Muslim, in order")
    @GetMapping(path = "/virtues", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoAdhkarVirtues>> getVirtues(Locale locale) {
        return ok(locale, HttpCaching.CONTENT, service.getVirtues());
    }

    /**
     * Searches the books of adhkar.
     *
     * @param q      words, with or without tashkeel
     * @param book   the book searched in; none for all
     * @param page   the page, from 0
     * @param size   texts a page, 1 to 50
     * @param locale the request's language
     * @return {@code 200} with one page
     */
    @Operation(summary = "Search the texts of Hisn al-Muslim and of the other books of adhkar, in one or in all")
    @GetMapping(path = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoBookSearch>> search(
            @Parameter(description = "Words, with or without tashkeel") @RequestParam @NotBlank @Size(max = 200) String q,
            @Parameter(description = "The book searched in: HISN_ALMUSLIM or a code of /v1/books; none for all")
            @RequestParam(required = false) @Size(max = 30) String book,
            @RequestParam(defaultValue = "0") @Min(0) @Max(5000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size, Locale locale) {
        return ok(locale, HttpCaching.REVISED, books.search(q, HisnBook.KIND, book, page, size));
    }

    /**
     * A successful answer, cached.
     *
     * @param locale  the request's language
     * @param caching how long it may be kept: the search also reads the books added later
     * @param data    the answer's data
     * @param <T>     its type
     * @return {@code 200}, varying with the language
     */
    private <T> ResponseEntity<BaseResponse<T>> ok(Locale locale, CacheControl caching, T data) {
        return ResponseEntity.ok()
                .cacheControl(caching)
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"), data));
    }
}
