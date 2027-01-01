package io.github.omarsherifsayed.tajweed.business.cause.controller;

import io.github.omarsherifsayed.tajweed.business.cause.schema.response.DtoAyahCauses;
import io.github.omarsherifsayed.tajweed.business.cause.service.AyahCauseRetrievalService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * Why an ayah was revealed (F34), in Arabic, each book by its name and its texts whole.
 *
 * <p>An unknown ayah answers {@code 404 NOT_FOUND_AYAH}. The books are private and are read into a running database, so an answer is
 * asked about each time.
 */
@Tag(name = "Causes of revelation", description = "Why an ayah was revealed, as the scholars' books report it.")
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class AyahCauseRetrievalController {

    /** Reads the causes. */
    private final AyahCauseRetrievalService service;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * Why an ayah was revealed.
     *
     * @param surahNumber the surah, 1 to 114
     * @param ayahNumber  the ayah
     * @param locale      the request's language (for the message)
     * @return {@code 200} with the books; an empty list when none speaks of the ayah
     */
    @Operation(summary = "Why an ayah was revealed, book by book, in Arabic")
    @GetMapping(path = "/surahs/{surahNumber}/ayahs/{ayahNumber}/causes", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoAyahCauses>> getAyahCauses(
            @PathVariable @Min(1) @Max(114) int surahNumber, @PathVariable @Min(1) @Max(286) int ayahNumber, Locale locale) {
        return ResponseEntity.ok()
                .cacheControl(HttpCaching.REVISED)
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"), service.getAyahCauses(surahNumber, ayahNumber)));
    }
}
