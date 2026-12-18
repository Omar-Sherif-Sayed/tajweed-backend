package io.github.omarsherifsayed.tajweed.business.translation.controller;

import io.github.omarsherifsayed.tajweed.business.translation.schema.response.DtoSurahTranslations;
import io.github.omarsherifsayed.tajweed.business.translation.service.TranslationRetrievalService;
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
 * A surah's translations of the meanings in the request's language (Accept-Language) — from QuranEnc and the Quran
 * Foundation, each with its own source.
 */
@Tag(name = "Translations")
@RestController
@RequestMapping("/v1/surahs")
@RequiredArgsConstructor
public class TranslationRetrievalController {

    /** Builds the answers. */
    private final TranslationRetrievalService translationRetrievalService;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * A surah's translations.
     *
     * @param surahNumber the surah, 1 to 114
     * @param locale      the request's language — it chooses the translations
     * @return {@code 200} with every kept translation and its source, none when the language has none
     */
    @Operation(summary = "A surah's translations of the meanings in the request's language, each with its source")
    @GetMapping(value = "/{surahNumber}/translations", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoSurahTranslations>> getSurahTranslations(@PathVariable int surahNumber,
                                                                                    Locale locale) {
        return ResponseEntity.ok()
                .cacheControl(HttpCaching.CONTENT)
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"),
                        translationRetrievalService.getSurahTranslations(surahNumber, locale)));
    }
}
