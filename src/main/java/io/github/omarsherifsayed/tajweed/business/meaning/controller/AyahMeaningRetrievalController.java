package io.github.omarsherifsayed.tajweed.business.meaning.controller;

import io.github.omarsherifsayed.tajweed.business.meaning.schema.response.DtoAyahMeanings;
import io.github.omarsherifsayed.tajweed.business.meaning.service.AyahMeaningRetrievalService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * The meanings of an ayah's difficult words (F34), in Arabic, each book by its name.
 *
 * <p>An unknown ayah answers {@code 404 NOT_FOUND_AYAH}. As the books are read into a running database, an answer is not kept
 * until both are there.
 */
@Tag(name = "Word meanings", description = "What helps to understand an ayah: the meanings of its difficult words.")
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class AyahMeaningRetrievalController {

    /** Reads the meanings. */
    private final AyahMeaningRetrievalService service;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * The meanings of an ayah's words.
     *
     * @param surahNumber the surah, 1 to 114
     * @param ayahNumber  the ayah
     * @param locale      the request's language (for the message)
     * @return {@code 200} with the books; an empty list when none explains a word of the ayah
     */
    @Operation(summary = "The meanings of an ayah's difficult words, book by book, in Arabic")
    @GetMapping(path = "/surahs/{surahNumber}/ayahs/{ayahNumber}/meanings", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoAyahMeanings>> getAyahMeanings(
            @PathVariable @Min(1) @Max(114) int surahNumber, @PathVariable @Min(1) @Max(286) int ayahNumber, Locale locale) {
        return ResponseEntity.ok()
                .cacheControl(service.isLoaded() ? HttpCaching.CHECKED_DAILY : CacheControl.noStore())
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"), service.getAyahMeanings(surahNumber, ayahNumber)));
    }
}
