package io.github.omarsherifsayed.tajweed.business.translation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.translation.scheduler.QuranEncTranslationSync;
import io.github.omarsherifsayed.tajweed.business.translation.scheduler.TranslationChoice;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Proves the QuranEnc translations against a stand-in QuranEnc: every chosen translation is kept whole with its version
 * and served with its source and footnotes; an unchanged version is not fetched again; a changed one is; a translation
 * missing an ayah is refused and its kept rows stay; an ayah the source leaves empty is served empty.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class QuranEncTranslationSyncIntegrationTest {

    /** A key QuranEnc's list does not give (as on 2026-12-18). */
    private static final String UNLISTED = "russian_aboadel";

    /** The versions the stand-in lists, by key. */
    private static final Map<String, String> VERSIONS = new ConcurrentHashMap<>();

    /** The keys the stand-in answers with one ayah missing. */
    private static final Set<String> BROKEN = ConcurrentHashMap.newKeySet();

    /** The surah requests the stand-in answered. */
    private static final AtomicInteger SURAH_REQUESTS = new AtomicInteger();

    /** The ayahs of our database, by surah: their numbers. */
    private static final Map<Integer, List<Integer>> AYAHS = new ConcurrentHashMap<>();

    /** The stand-in. */
    private static final HttpServer SERVER = start();

    /** The sync. */
    @Autowired
    private QuranEncTranslationSync sync;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /**
     * Points the backend at the stand-in.
     *
     * @param registry the test's properties
     */
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("tajweed.quranenc.base-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort() + "/api/v1");
        registry.add("tajweed.quranenc.delay", () -> "0s");
    }

    /** Stops the stand-in. */
    @AfterAll
    static void stop() {
        SERVER.stop(0);
    }

    @Test
    @DisplayName("Kept whole with its version and footnotes; unchanged not refetched; changed refetched; broken refused")
    void keepsAndServes() throws Exception {
        // given
        jdbcTemplate.update("delete from translation where provider = 'QURAN_FOUNDATION'"); // the database is shared
        jdbcTemplate.query("select surah_id, number_in_surah from ayah order by pk_id", rs -> {
            AYAHS.computeIfAbsent(rs.getInt(1), s -> new ArrayList<>()).add(rs.getInt(2));
        });
        List<TranslationChoice> chosen = TranslationChoice.of(TranslationChoice.QURANENC);
        for (TranslationChoice c : chosen) {
            if (!UNLISTED.equals(c.sourceKey())) {
                VERSIONS.put(c.sourceKey(), "1.0.0");
            }
        }

        // when
        int written = sync.run();

        // then: every chosen translation whole
        assertThat(written).isEqualTo(chosen.size() * 6236);
        assertThat(syncStatus()).isEqualTo("OK");
        mockMvc.perform(get("/v1/surahs/1/translations").header("Accept-Language", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.translations.length()").value(1))
                .andExpect(jsonPath("$.data.translations[0].source.provider").value("QURANENC"))
                .andExpect(jsonPath("$.data.translations[0].source.providerName").value("QuranEnc.com"))
                .andExpect(jsonPath("$.data.translations[0].source.name").value("Title english_saheeh"))
                .andExpect(jsonPath("$.data.translations[0].source.translator").value("Translated by english_saheeh"))
                .andExpect(jsonPath("$.data.translations[0].source.version").value("1.0.0"))
                .andExpect(jsonPath("$.data.translations[0].source.quranEncUrl")
                        .value("https://quranenc.com/en/browse/english_saheeh"))
                .andExpect(jsonPath("$.data.translations[0].ayahs.length()").value(7))
                .andExpect(jsonPath("$.data.translations[0].ayahs[1].text").value("english_saheeh 1:2[1]"))
                .andExpect(jsonPath("$.data.translations[0].ayahs[1].footnotes").value("[1] a note on 1:2"))
                .andExpect(jsonPath("$.data.translations[0].ayahs[0].footnotes").isEmpty());
        mockMvc.perform(get("/v1/surahs/1/translations").header("Accept-Language", "ru"))
                .andExpect(jsonPath("$.data.translations[0].source.name").value("Russian Translation - Abu Adel"))
                .andExpect(jsonPath("$.data.translations[0].source.version").isEmpty());
        mockMvc.perform(get("/v1/surahs/20/translations").header("Accept-Language", "ko"))
                .andExpect(jsonPath("$.data.translations[0].ayahs[4].ayahNumber").value(5))
                .andExpect(jsonPath("$.data.translations[0].ayahs[4].text").value(""));
        mockMvc.perform(get("/v1/surahs/1/translations").header("Accept-Language", "ms"))
                .andExpect(jsonPath("$.data.translations.length()").value(0));

        // when: nothing changed
        int requests = SURAH_REQUESTS.get();
        int again = sync.run();

        // then: no translation fetched again
        assertThat(again).isZero();
        assertThat(SURAH_REQUESTS.get()).isEqualTo(requests);

        // when: English has a new version, German's new version comes without its last ayah
        VERSIONS.put("english_saheeh", "1.0.1");
        VERSIONS.put("german_bubenheim", "1.0.1");
        BROKEN.add("german_bubenheim");
        int third = sync.run();

        // then: English refetched, German refused and kept as it was
        assertThat(third).isEqualTo(6236);
        assertThat(syncStatus()).isEqualTo("FAILED");
        assertThat(jdbcTemplate.queryForObject("select source_version from translation where source_key = ?",
                String.class, "german_bubenheim")).isEqualTo("1.0.0");
        assertThat(jdbcTemplate.queryForObject("select count(*) from translation_text t join translation r "
                + "on r.pk_id = t.translation_id where r.source_key = ?", Integer.class, "german_bubenheim"))
                .isEqualTo(6236);
        mockMvc.perform(get("/v1/surahs/1/translations").header("Accept-Language", "en"))
                .andExpect(jsonPath("$.data.translations[0].source.version").value("1.0.1"));
    }

    /**
     * The sync's last status.
     *
     * @return {@code OK} or {@code FAILED}
     */
    private String syncStatus() {
        return jdbcTemplate.queryForObject("select status from content_sync where code = ?", String.class,
                QuranEncTranslationSync.CODE);
    }

    /**
     * Starts the stand-in.
     *
     * @return the server
     */
    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/v1", QuranEncTranslationSyncIntegrationTest::answer);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Answers QuranEnc's API: the list, and a surah of a translation.
     *
     * @param e the request
     * @throws IOException if the answer cannot be written
     */
    private static void answer(HttpExchange e) throws IOException {
        String path = e.getRequestURI().getPath();
        if (path.endsWith("/translations/list")) {
            StringBuilder json = new StringBuilder("{\"translations\":[");
            VERSIONS.forEach((key, version) -> json.append(json.length() > 17 ? "," : "").append("{\"key\":\"")
                    .append(key).append("\",\"version\":\"").append(version).append("\",\"last_update\":1772061267,")
                    .append("\"title\":\"Title ").append(key).append("\",\"description\":\"Translated by ")
                    .append(key).append("\"}"));
            write(e, 200, json.append("]}").toString());
            return;
        }
        String[] p = path.split("/");
        if (p.length >= 2 && path.contains("/translation/sura/")) {
            String key = p[p.length - 2];
            int surah = Integer.parseInt(p[p.length - 1]);
            SURAH_REQUESTS.incrementAndGet();
            List<Integer> numbers = AYAHS.get(surah);
            int n = BROKEN.contains(key) && surah == 114 ? numbers.size() - 1 : numbers.size();
            StringBuilder json = new StringBuilder("{\"result\":[");
            for (int i = 0; i < n; i++) {
                int aya = numbers.get(i);
                boolean empty = "korean_rwwad".equals(key) && surah == 20 && aya == 5;
                boolean note = surah == 1 && aya == 2;
                json.append(i == 0 ? "" : ",").append("{\"id\":\"").append(surah * 1000 + aya)
                        .append("\",\"sura\":\"").append(surah).append("\",\"aya\":\"").append(aya)
                        .append("\",\"arabic_text\":\"\",\"translation\":\"")
                        .append(empty ? "" : key + " " + surah + ":" + aya + (note ? "[1]" : ""))
                        .append("\",\"footnotes\":\"").append(note ? "[1] a note on 1:2" : "").append("\"}");
            }
            write(e, 200, json.append("]}").toString());
            return;
        }
        write(e, 404, "");
    }

    /**
     * Writes an answer.
     *
     * @param e      the request
     * @param status the status
     * @param body   the JSON
     * @throws IOException if it cannot be written
     */
    private static void write(HttpExchange e, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().add("Content-Type", "application/json");
        e.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            try (OutputStream out = e.getResponseBody()) {
                out.write(bytes);
            }
        }
        e.close();
    }
}
