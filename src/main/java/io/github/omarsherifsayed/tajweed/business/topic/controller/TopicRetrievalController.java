package io.github.omarsherifsayed.tajweed.business.topic.controller;

import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopic;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicName;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassagePage;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicStation;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopics;
import io.github.omarsherifsayed.tajweed.business.topic.service.TopicRetrievalService;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /v1/topics} — «أبواب العلم» (F54): the subjects in their groups, a subject's path, a station with its ayahs and its
 * chapters, and the ayahs whose explanation names the subject.
 *
 * <p>An unknown subject or station answers {@code 404 NOT_FOUND_TOPIC}.
 */
@Tag(name = "Topics", description = "The subjects: the ayahs and the chapters of the books that speak of each, gathered.")
@RestController
@RequestMapping("/v1/topics")
@RequiredArgsConstructor
public class TopicRetrievalController {

    /** Builds the answers. */
    private final TopicRetrievalService service;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * The subjects.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the groups
     */
    @Operation(summary = "The groups of subjects, each subject with what it holds counted")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoTopics>> getTopics(Locale locale) {
        return ok(locale, service.getTopics());
    }

    /**
     * Every subject, by its name alone, for a search by name.
     *
     * @param locale the request's language (for the message)
     * @return {@code 200} with the names
     */
    @Operation(summary = "Every subject by its name alone, for a search")
    @GetMapping(path = "/names", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<List<DtoTopicName>>> getNames(Locale locale) {
        return ok(locale, service.getNames());
    }

    /**
     * A subject.
     *
     * @param code   its code
     * @param locale the request's language
     * @return {@code 200} with its path, its books, its surahs and its links
     */
    @Operation(summary = "A subject: its stations, its books, the surahs whose explanation names it")
    @GetMapping(path = "/{code}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoTopic>> getTopic(@PathVariable String code, Locale locale) {
        return ok(locale, service.getTopic(code));
    }

    /**
     * A station.
     *
     * @param code     the subject's code
     * @param position the station's place, from 1
     * @param locale   the request's language
     * @return {@code 200} with its ayahs, then its chapters
     */
    @Operation(summary = "A station: its ayahs with their explanation, then the chapters of the books, whole")
    @GetMapping(path = "/{code}/stations/{position}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoTopicStation>> getStation(@PathVariable String code, @PathVariable int position,
                                                                    Locale locale) {
        return ok(locale, service.getStation(code, position));
    }

    /**
     * The ayahs whose explanation names a subject.
     *
     * @param code   the subject's code
     * @param surah  one surah; none for all
     * @param page   the page, from 0
     * @param size   the page's size, 1 to 50
     * @param locale the request's language
     * @return {@code 200} with one page
     */
    @Operation(summary = "The ayahs whose explanation in «التفسير الميسر» names the subject; not an index of all its ayahs")
    @GetMapping(path = "/{code}/ayahs", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoTopicPassagePage>> getAyahs(@PathVariable String code,
            @Parameter(description = "One surah; none for all") @RequestParam(required = false) @Min(1) @Max(114) Integer surah,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size, Locale locale) {
        return ok(locale, service.getAyahs(code, surah, page, size));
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
