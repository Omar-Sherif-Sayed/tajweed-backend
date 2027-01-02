package io.github.omarsherifsayed.tajweed.business.life.controller;

import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLife;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePartNames;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePartPage;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePassage;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeTeachers;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLives;
import io.github.omarsherifsayed.tajweed.business.life.service.LifeRetrievalService;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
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
 * {@code /v1/lives} — «السير» (F20, F55, F22, F21, F51): the parts with their lives, a part's page, a life whole, and a place of the Quran
 * a life names.
 *
 * <p>An unknown part or life answers {@code 404 NOT_FOUND_LIFE}.
 */
@Tag(name = "Lives", description = "The prophets, the Seerah, the Companions with the Caliphs, and the scholars: their ayahs, hadiths and books.")
@RestController
@RequestMapping("/v1/lives")
@RequiredArgsConstructor
public class LifeRetrievalController {

    /** Builds the answers. */
    private final LifeRetrievalService service;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * Every life.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the parts
     */
    @Operation(summary = "Every life by its part, with what it holds counted")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoLives>> getLives(Locale locale) {
        return ok(locale, service.getLives());
    }

    /**
     * Every life, by its name alone: a tenth of {@link #getLives}, for a search by name.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the names
     */
    @Operation(summary = "Every life by its name alone, for a search")
    @GetMapping(path = "/names", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<List<DtoLifePartNames>>> getNames(Locale locale) {
        return ok(locale, service.getNames());
    }

    /**
     * A part.
     *
     * @param part   {@code prophets}, {@code seerah}, {@code companions} or {@code scholars}
     * @param locale the request's language
     * @return {@code 200} with its lives, the hadiths its groups open with, its kinships and its chapters by title
     */
    @Operation(summary = "A part (prophets, seerah, companions, scholars): its lives, the hadiths its groups open with, its kinships")
    @GetMapping(path = "/{part}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoLifePartPage>> getLifePart(@PathVariable String part, Locale locale) {
        return ok(locale, service.getPart(part));
    }

    /**
     * A life.
     *
     * @param part   its part
     * @param code   its code
     * @param locale the request's language
     * @return {@code 200} with its ayahs, then its hadiths, then its chapters
     */
    @Operation(summary = "A life: its ayahs, then its chapters of hadith whole, then the scholars' chapters by title")
    @GetMapping(path = "/{part}/{code}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoLife>> getLife(@PathVariable String part, @PathVariable String code, Locale locale) {
        return ok(locale, service.getLife(part, code));
    }

    /**
     * Who learnt from whom.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the men and the links
     */
    @Operation(summary = "Who learnt from whom among the lives: the men, and the links with the book's sentence that says so")
    @GetMapping(path = "/teachers", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoLifeTeachers>> getTeachers(Locale locale) {
        return ok(locale, service.getTeachers(null, null));
    }

    /**
     * The teachers and the students of a life.
     *
     * @param part   its part
     * @param code   its code
     * @param locale the request's language
     * @return {@code 200} with its links, none when no book here states one
     */
    @Operation(summary = "The teachers and the students of a life, each with the book's sentence that says so")
    @GetMapping(path = "/{part}/{code}/teachers", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoLifeTeachers>> getLifeTeachers(@PathVariable String part, @PathVariable String code, Locale locale) {
        return ok(locale, service.getTeachers(part, code));
    }

    /**
     * A place of the Quran.
     *
     * @param surah  the surah
     * @param from   the first ayah
     * @param to     the last ayah
     * @param locale the request's language
     * @return {@code 200} with its text and its explanation
     */
    @Operation(summary = "A place of the Quran a life names: its text with its explanation in «التفسير الميسر»")
    @GetMapping(path = "/passages/{surah}/{from}/{to}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoLifePassage>> getLifePassage(@PathVariable @Min(1) @Max(114) int surah,
            @PathVariable @Min(1) @Max(286) int from, @PathVariable @Min(1) @Max(286) int to, Locale locale) {
        return ok(locale, service.getPassage(surah, from, to));
    }

    /**
     * A successful answer, kept but asked about each time: a book may be added without a new version.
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
