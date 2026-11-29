package io.github.omarsherifsayed.tajweed.business.quran.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.omarsherifsayed.tajweed.business.quran.enums.RevelationType;
import io.github.omarsherifsayed.tajweed.business.quran.schema.response.DtoSurah;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationClient;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationException;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Proves how the surah names' meanings are taken from the Quran Foundation: only in the language asked for (never
 * their English fallback), not for Arabic or English, kept a day, and never failing the surah list.
 */
class SurahMeaningServiceImplTest {

    /** The 114 surahs, with names only from Tanzil. */
    private static final List<DtoSurah> SURAHS = IntStream.rangeClosed(1, 114)
            .mapToObj(n -> new DtoSurah(n, "س" + n, "S" + n, "E" + n, RevelationType.MECCAN, n, 3, 1, null))
            .toList();

    /** Credentials set, as in production. */
    private static final QuranFoundationProperties PROPERTIES = new QuranFoundationProperties(true, "id", "secret",
            "production", "0 0 3 * * *", Duration.ofDays(6), Duration.ofSeconds(5), null, null, null);

    /**
     * A chapters answer with 114 names in one language.
     *
     * @param language the language the names are in
     * @return the JSON
     */
    private static JsonNode chapters(String language) {
        StringBuilder json = new StringBuilder("{\"chapters\":[");
        for (int n = 1; n <= 114; n++) {
            json.append(n > 1 ? "," : "").append("{\"id\":").append(n)
                    .append(",\"translated_name\":{\"language_name\":\"").append(language)
                    .append("\",\"name\":\"M").append(n).append("\"}}");
        }
        return JsonMapper.builder().build().readTree(json.append("]}").toString());
    }

    @Test
    @DisplayName("A language the Quran Foundation has gets the meaning of every name, read once a day")
    void addsTheMeaningsOfALanguageItHas() {
        // given
        QuranFoundationClient client = mock(QuranFoundationClient.class);
        when(client.get("/api/v4/chapters?language=ur")).thenReturn(chapters("urdu"));
        SurahMeaningServiceImpl service = new SurahMeaningServiceImpl(client, PROPERTIES,
                Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC));

        // when
        List<DtoSurah> first = service.withMeanings(SURAHS, Locale.forLanguageTag("ur"));
        service.withMeanings(SURAHS, Locale.forLanguageTag("ur"));

        // then
        assertThat(first.getFirst().nameMeaning()).isEqualTo("M1");
        assertThat(first.get(113).nameMeaning()).isEqualTo("M114");
        assertThat(first.getFirst().nameTransliteration()).isEqualTo("S1");
        verify(client, times(1)).get(anyString());
    }

    @Test
    @DisplayName("Their English fallback for another language is not shown as that language")
    void leavesOutTheEnglishFallback() {
        // given: Japanese answered in English
        QuranFoundationClient client = mock(QuranFoundationClient.class);
        when(client.get("/api/v4/chapters?language=ja")).thenReturn(chapters("english"));
        SurahMeaningServiceImpl service = new SurahMeaningServiceImpl(client, PROPERTIES, Clock.systemUTC());

        // when / then
        assertThat(service.withMeanings(SURAHS, Locale.JAPANESE)).allMatch(s -> s.nameMeaning() == null);
    }

    @Test
    @DisplayName("Arabic and English are not asked: Tanzil's names serve them")
    void doesNotAskForArabicOrEnglish() {
        // given
        QuranFoundationClient client = mock(QuranFoundationClient.class);
        SurahMeaningServiceImpl service = new SurahMeaningServiceImpl(client, PROPERTIES, Clock.systemUTC());

        // when
        service.withMeanings(SURAHS, Locale.forLanguageTag("ar"));
        service.withMeanings(SURAHS, Locale.ENGLISH);

        // then
        verifyNoInteractions(client);
    }

    @Test
    @DisplayName("When the Quran Foundation cannot be reached, the surahs are returned as they are")
    void neverFailsTheList() {
        // given
        QuranFoundationClient client = mock(QuranFoundationClient.class);
        when(client.get(anyString())).thenThrow(new QuranFoundationException(503, "down", "test"));
        SurahMeaningServiceImpl service = new SurahMeaningServiceImpl(client, PROPERTIES, Clock.systemUTC());

        // when / then
        assertThat(service.withMeanings(SURAHS, Locale.FRENCH)).isEqualTo(SURAHS);
    }
}
