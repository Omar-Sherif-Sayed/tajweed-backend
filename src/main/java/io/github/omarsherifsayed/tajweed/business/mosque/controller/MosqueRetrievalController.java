package io.github.omarsherifsayed.tajweed.business.mosque.controller;

import io.github.omarsherifsayed.tajweed.business.mosque.schema.response.DtoMosqueCell;
import io.github.omarsherifsayed.tajweed.business.mosque.service.MosqueRetrievalService;
import io.github.omarsherifsayed.tajweed.general.i18n.MessageService;
import io.github.omarsherifsayed.tajweed.general.schema.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.github.omarsherifsayed.tajweed.general.config.HttpCaching;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The mosques of a half-degree square (F46) — the client asks for the squares around the visitor. */
@Tag(name = "Mosques")
@RestController
@RequestMapping("/v1/mosques")
@RequiredArgsConstructor
public class MosqueRetrievalController {

    /** Builds the answers. */
    private final MosqueRetrievalService mosqueRetrievalService;

    /** Reads the success message in the request's language. */
    private final MessageService messages;

    /**
     * The mosques of a square.
     *
     * @param cell   the square, {@code latIndex:lonIndex} — its south-west corner times two (e.g. {@code 60:62})
     * @param locale the request's language (for the message)
     * @return {@code 200} with the square and its mosques
     */
    @Operation(summary = "The mosques of a half-degree square, from OpenStreetMap (© OpenStreetMap contributors, ODbL)")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BaseResponse<DtoMosqueCell>> getCell(@RequestParam String cell, Locale locale) {
        return ResponseEntity.ok()
                .cacheControl(HttpCaching.CONTENT)
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE)
                .body(BaseResponse.ok(messages.get(locale, "response.success"), mosqueRetrievalService.getCell(cell)));
    }
}
