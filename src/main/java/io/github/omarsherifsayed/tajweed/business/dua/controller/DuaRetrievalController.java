package io.github.omarsherifsayed.tajweed.business.dua.controller;

import io.github.omarsherifsayed.tajweed.business.dua.schema.response.DtoDuaBooks;
import io.github.omarsherifsayed.tajweed.business.dua.schema.response.DtoDuaChapter;
import io.github.omarsherifsayed.tajweed.business.dua.service.DuaRetrievalService;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /v1/duas} — the duas (F23), the ruqyah (F38), the Names of Allah (F39) and the adhkar of al-Nawawi (F12): the books with their chapters,
 * and a chapter with all it holds.
 *
 * <p>An unknown book or chapter answers {@code 404 NOT_FOUND_DUA_CHAPTER}. The books do not change, so the answers are
 * cached like the rest of the content.
 */
@Tag(name = "Duas", description = "The duas, the ruqyah, the Names of Allah and al-Nawawi's adhkar: books and chapters.")
@RestController
@RequestMapping("/v1/duas")
@RequiredArgsConstructor
public class DuaRetrievalController {

    /** Builds the answers. */
    private final DuaRetrievalService service;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * The books.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the books and their chapters
     */
    @Operation(summary = "The books of duas, ruqyah, adhkar and the Names of Allah, each with its chapters, and the Names")
    @GetMapping(path = "/books", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoDuaBooks>> getDuaBooks(Locale locale) {
        return ok(locale, service.getBooks());
    }

    /**
     * One chapter.
     *
     * @param code   the book's code
     * @param number the chapter's place in the book
     * @param locale the request's language
     * @return {@code 200} with the chapter
     */
    @Operation(summary = "One chapter with its duas, footnotes, Quran passages, counts and source")
    @GetMapping(path = "/books/{code}/chapters/{number}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoDuaChapter>> getDuaChapter(@PathVariable String code, @PathVariable int number,
            Locale locale) {
        return ok(locale, service.getChapter(code, number));
    }

    /**
     * A successful answer, cached.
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
