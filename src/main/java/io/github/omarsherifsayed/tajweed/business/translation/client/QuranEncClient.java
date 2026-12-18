package io.github.omarsherifsayed.tajweed.business.translation.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * QuranEnc's API ({@code https://quranenc.com/api/v1}, no key — read 2026-12-18 on {@code quranenc.com/en/home/api}).
 * Every answer is returned as received, a string, so that nothing is changed by a conversion.
 */
@HttpExchange(accept = "application/json")
public interface QuranEncClient {

    /**
     * Every translation QuranEnc lists.
     *
     * @param localization the language of the titles and descriptions
     * @return a JSON object {@code {translations: [{key, language_iso_code, version, last_update, title,
     *         description, ...}]}}
     */
    @GetExchange("/translations/list")
    String translations(@RequestParam("localization") String localization);

    /**
     * Every ayah of a surah in one translation.
     *
     * @param key   the translation's key, e.g. {@code english_saheeh}
     * @param surah the surah, 1 to 114
     * @return a JSON object {@code {result: [{id, sura, aya, arabic_text, translation, footnotes}]}} — numbers as
     *         strings
     */
    @GetExchange("/translation/sura/{key}/{surah}")
    String surah(@PathVariable("key") String key, @PathVariable("surah") int surah);
}
