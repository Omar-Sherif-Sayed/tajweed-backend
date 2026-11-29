package io.github.omarsherifsayed.tajweed.business.quran.service.impl;

import io.github.omarsherifsayed.tajweed.business.quran.schema.response.DtoSurah;
import io.github.omarsherifsayed.tajweed.business.quran.service.SurahMeaningService;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationClient;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationException;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * Reads {@code /api/v4/chapters?language=…} from the Quran Foundation and keeps each language's answer in memory for a
 * day — never in the database or a file, and far within their rule that a copy kept longer than a week goes through
 * Content Sync (developer terms, read 2026-11-21). A name's meaning is used only when the answer is in the language
 * asked for: the Quran Foundation falls back to English for the languages it lacks, and that English is not shown as
 * if it were the visitor's language. Arabic and English are left out — Tanzil's metadata already gives them.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SurahMeaningServiceImpl implements SurahMeaningService {

    /** How long a language's meanings are kept. */
    static final Duration KEEP = Duration.ofDays(1);

    /** How long a failure is remembered before asking again. */
    static final Duration RETRY_AFTER = Duration.ofMinutes(10);

    /** The Quran Foundation's name of each interface language, as its chapters answer states it (2026-11-29). */
    static final Map<String, String> QF_LANGUAGE = Map.ofEntries(
            Map.entry("ru", "russian"), Map.entry("es", "spanish"), Map.entry("de", "german"),
            Map.entry("it", "italian"), Map.entry("fr", "french"), Map.entry("ur", "urdu"), Map.entry("hi", "hindi"),
            Map.entry("ko", "korean"), Map.entry("id", "indonesian"), Map.entry("ja", "japanese"),
            Map.entry("zh", "chinese"), Map.entry("tr", "turkish"), Map.entry("bn", "bengali"),
            Map.entry("fa", "persian"), Map.entry("ms", "malay"), Map.entry("sw", "swahili"), Map.entry("ha", "hausa"),
            Map.entry("pt", "portuguese"), Map.entry("ps", "pashto"), Map.entry("uz", "uzbek"));

    /** The Quran Foundation's content API. */
    private final QuranFoundationClient client;

    /** Its settings (whether the credentials are set). */
    private final QuranFoundationProperties properties;

    /** The clock, for the day's keeping. */
    private final Clock clock;

    /** Each language's meanings by surah number, and when they were read. */
    private final Map<String, Kept> kept = new ConcurrentHashMap<>();

    /**
     * A language's meanings and when they stop being used.
     *
     * @param meanings  the meaning of each surah's name, by number (empty after a failure)
     * @param freshTill when they are read again
     */
    record Kept(Map<Integer, String> meanings, Instant freshTill) {
    }

    /**
     * {@inheritDoc}
     *
     * @param surahs the surahs
     * @param locale the request's language
     * @return the surahs, in the same order
     */
    @Override
    public List<DtoSurah> withMeanings(List<DtoSurah> surahs, Locale locale) {
        String qfLanguage = QF_LANGUAGE.get(locale.getLanguage());
        if (qfLanguage == null || !properties.hasCredentials()) {
            return surahs;
        }
        Map<Integer, String> meanings = meanings(locale.getLanguage(), qfLanguage);
        if (meanings.isEmpty()) {
            return surahs;
        }
        return surahs.stream().map(s -> s.withNameMeaning(meanings.get(s.number()))).toList();
    }

    /**
     * A language's meanings, read again when a day has passed.
     *
     * @param code       the interface language's code
     * @param qfLanguage its name at the Quran Foundation
     * @return the meanings by surah number, empty when the Quran Foundation has none in that language or cannot be reached
     */
    private Map<Integer, String> meanings(String code, String qfLanguage) {
        Instant now = clock.instant();
        Kept k = kept.get(code);
        if (k != null && now.isBefore(k.freshTill())) {
            return k.meanings();
        }
        try {
            JsonNode chapters = client.get("/api/v4/chapters?language=" + code).path("chapters");
            Map<Integer, String> read = new HashMap<>();
            for (JsonNode c : chapters) {
                JsonNode name = c.path("translated_name");
                if (qfLanguage.equals(name.path("language_name").asString(""))) {
                    String meaning = name.path("name").asString("").strip();
                    if (!meaning.isEmpty()) {
                        read.put(c.path("id").asInt(), meaning);
                    }
                }
            }
            Map<Integer, String> result = read.size() == 114 ? Map.copyOf(read) : Map.of();
            kept.put(code, new Kept(result, now.plus(KEEP)));
            log.info("Surah name meanings for {}: {}", code, result.isEmpty() ? "none in that language" : "114");
            return result;
        } catch (QuranFoundationException e) {
            log.warn("Surah name meanings for {} not read: {}", code, e.getMessage());
            kept.put(code, new Kept(Map.of(), now.plus(RETRY_AFTER)));
            return Map.of();
        }
    }
}
