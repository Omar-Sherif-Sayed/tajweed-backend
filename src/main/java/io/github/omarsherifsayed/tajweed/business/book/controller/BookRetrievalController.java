package io.github.omarsherifsayed.tajweed.business.book.controller;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarSearch;
import io.github.omarsherifsayed.tajweed.business.adhkar.service.AdhkarRetrievalService;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBooks;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookChapter;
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
import jakarta.validation.constraints.Pattern;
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
 * {@code /v1/books} — the duas (F23), the ruqyah (F38), the Names of Allah (F39), the adhkar of al-Nawawi (F12), Ibn Kathir's virtues of the
 * Quran (F29) and the books of knowledge (F14, F54): the books with their chapters, a chapter with all it holds, and a search in the texts of one kind of books.
 *
 * <p>An unknown book or chapter answers {@code 404 NOT_FOUND_BOOK_CHAPTER}. The books do not change, so the answers are
 * cached like the rest of the content.
 */
@Tag(name = "Books", description = "The duas, the ruqyah, the Names of Allah, al-Nawawi's adhkar, the virtues of the Quran and the books of knowledge: books, chapters, search.")
@RestController
@RequestMapping("/v1/books")
@RequiredArgsConstructor
public class BookRetrievalController {

    /** The kinds of books: the section each is shown in. */
    private static final String KINDS = "DUA|RUQYAH|NAMES|ADHKAR|VIRTUES|KNOWLEDGE";

    /** Builds the answers. */
    private final BookRetrievalService service;

    /** Searches the texts of the books. */
    private final AdhkarRetrievalService texts;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * The books of one kind, or every book: a section asks for its own, the library (F14) for all.
     *
     * @param kind   the kind of the books; none for every book
     * @param locale the request's language (for the message)
     * @return {@code 200} with the books and their chapters
     */
    @Operation(summary = "The books of duas, ruqyah, adhkar, virtues, knowledge and the Names of Allah, each with its chapters, and the Names")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoBooks>> getBooks(
            @Parameter(description = "The kind of the books; none for every book")
            @RequestParam(required = false) @Pattern(regexp = KINDS) String kind,
            Locale locale) {
        return ok(locale, service.getBooks(kind));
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
    @GetMapping(path = "/{code}/chapters/{number}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoBookChapter>> getBookChapter(@PathVariable String code, @PathVariable int number,
            Locale locale) {
        return ok(locale, service.getChapter(code, number));
    }

    /**
     * Searches the books of one kind, or every book (the library, F14).
     *
     * @param q      words, with or without tashkeel
     * @param kind   the kind of the books; none for every book, «حصن المسلم» among them
     * @param book   the book searched in; none for all of them
     * @param page   the page, from 0
     * @param size   texts a page, 1 to 50
     * @param locale the request's language
     * @return {@code 200} with one page
     */
    @Operation(summary = "Search the texts of the books of one kind or of every kind, in one of them or in all")
    @GetMapping(path = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoAdhkarSearch>> searchBooks(
            @Parameter(description = "Words, with or without tashkeel") @RequestParam @NotBlank @Size(max = 200) String q,
            @Parameter(description = "The kind of the books; none for every book")
            @RequestParam(required = false) @Pattern(regexp = KINDS) String kind,
            @Parameter(description = "The code of the book searched in; none for all of them")
            @RequestParam(required = false) @Size(max = 30) String book,
            @RequestParam(defaultValue = "0") @Min(0) @Max(5000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size, Locale locale) {
        return ok(locale, texts.search(q, kind, book, page, size));
    }

    /**
     * A successful answer, kept but asked about each time: a book can be added without a new version.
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
