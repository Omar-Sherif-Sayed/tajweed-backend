package io.github.omarsherifsayed.tajweed.business.translation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.translation.scheduler.TranslationSync;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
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
 * Proves the translations of the meanings against a stand-in Quran Foundation: the chosen English translation is kept
 * from its snapshot (every ayah once) and served with its source; a language with no chosen translation gets none; a
 * snapshot missing ayahs is refused and the kept rows stay.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TranslationSyncIntegrationTest {

    /** The stand-in. */
    private static final HttpServer SERVER = start();

    /** The database, for the stand-in's snapshot. */
    private static JdbcTemplate database;

    /** The sync. */
    @Autowired
    private TranslationSync sync;

    /** Whether the stand-in refuses every stored token. */
    private static volatile boolean refuseToken;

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
        String base = "http://127.0.0.1:" + SERVER.getAddress().getPort();
        registry.add("tajweed.quran-foundation.client-id", () -> "test-client");
        registry.add("tajweed.quran-foundation.client-secret", () -> "test-secret");
        registry.add("tajweed.quran-foundation.auth-url", () -> base + "/oauth2/token");
        registry.add("tajweed.quran-foundation.api-url", () -> base + "/content");
    }

    /** Stops the stand-in. */
    @AfterAll
    static void stop() {
        SERVER.stop(0);
    }

    @Test
    @DisplayName("English kept and served with its source; Malay has none; a broken snapshot is refused")
    void keepsAndServes() throws Exception {
        // given
        database = jdbcTemplate;
        jdbcTemplate.update("delete from translation where provider = 'QURANENC'"); // the database is shared

        // when
        int written = sync.run();

        // then
        assertThat(written).isEqualTo(6236);
        mockMvc.perform(get("/v1/surahs/1/translations").header("Accept-Language", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.translations.length()").value(1))
                .andExpect(jsonPath("$.data.translations[0].source.translator").value("Saheeh International"))
                .andExpect(jsonPath("$.data.translations[0].source.name").value("Saheeh International"))
                .andExpect(jsonPath("$.data.translations[0].source.quranEncUrl")
                        .value("https://quranenc.com/en/browse/english_saheeh"))
                .andExpect(jsonPath("$.data.translations[0].source.provider").value("QURAN_FOUNDATION"))
                .andExpect(jsonPath("$.data.translations[0].source.providerName").value("Quran Foundation"))
                .andExpect(jsonPath("$.data.translations[0].ayahs.length()").value(7))
                .andExpect(jsonPath("$.data.translations[0].ayahs[0].text").value("EN 1:1<sup foot_note=1>1</sup>"))
                .andExpect(jsonPath("$.data.translations[0].ayahs[0].footnotes").isEmpty());
        mockMvc.perform(get("/v1/surahs/1/translations").header("Accept-Language", "ms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.translations.length()").value(0));

        // when: the next sync brings a snapshot without its last ayah
        sync.run();

        // then
        assertThat(jdbcTemplate.queryForObject("select count(*) from translation_text", Integer.class)).isEqualTo(6236);
        assertThat(jdbcTemplate.queryForObject("select status from content_sync where code = ?", String.class,
                TranslationSync.CODE)).isEqualTo("FAILED");

        // when: the stored token is refused, as the Quran Foundation did when the list of translations had changed
        refuseToken = true;
        int again = sync.run();

        // then: the sync begins again by itself
        assertThat(again).isEqualTo(6236);
        assertThat(jdbcTemplate.queryForObject("select status || ' ' || sync_token from content_sync where code = ?",
                String.class, TranslationSync.CODE)).isEqualTo("OK token-1");
        assertThat(jdbcTemplate.queryForObject("select count(*) from translation_text", Integer.class)).isEqualTo(6236);
    }

    /**
     * Starts the stand-in.
     *
     * @return the server
     */
    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/oauth2/token", e -> write(e, 200,
                    "{\"access_token\":\"test-token\",\"token_type\":\"bearer\",\"expires_in\":3600}"));
            server.createContext("/content", TranslationSyncIntegrationTest::content);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Answers the Content API: only translation 20 is offered.
     *
     * @param e the request
     * @throws IOException if the answer cannot be written
     */
    private static void content(HttpExchange e) throws IOException {
        String path = e.getRequestURI().getPath();
        String query = e.getRequestURI().getQuery() == null ? "" : e.getRequestURI().getQuery();
        if (path.endsWith("/resources/translations")) {
            write(e, 200, "{\"translations\":[{\"id\":20,\"name\":\"Saheeh International\","
                    + "\"author_name\":\"Saheeh International\",\"language_name\":\"english\"}]}");
        } else if (path.endsWith("/resources/sync") && query.contains("bootstrap=true")
                && query.contains("resources=translations:20")) {
            write(e, 200, mutation("token-1", "RESOURCE_CREATE", ""));
        } else if (path.endsWith("/resources/sync") && query.contains("sync_token=") && refuseToken) {
            write(e, 422, "{\"message\":\"sync_token does not match the requested resources\","
                    + "\"type\":\"unprocessable_entity\",\"success\":false}");
        } else if (path.endsWith("/resources/sync") && query.contains("sync_token=token-1")) {
            write(e, 200, mutation("token-2", "RESOURCE_INVALIDATE", "?broken=1"));
        } else if (path.endsWith("/resources/snapshots/translations/20")) {
            write(e, 200, snapshot(query.contains("broken=1")));
        } else {
            write(e, 404, "{\"type\":\"not_found\"}");
        }
    }

    /**
     * A sync page with one whole-translation change.
     *
     * @param token  the next token
     * @param type   the change
     * @param suffix the snapshot address's query
     * @return the JSON
     */
    private static String mutation(String token, String type, String suffix) {
        return "{\"sync\":{\"has_more\":false,\"next_sync_token\":\"" + token + "\",\"mutations\":[{\"sequence\":1,"
                + "\"type\":\"" + type + "\",\"resource_group\":\"translations\",\"resource_id\":20,"
                + "\"snapshot_url\":\"/api/v4/resources/snapshots/translations/20" + suffix + "\"}]}}";
    }

    /**
     * A snapshot with a text for every ayah of our database (or all but the last).
     *
     * @param broken leave the last ayah out
     * @return the JSON
     */
    private static String snapshot(boolean broken) {
        List<Map<String, Object>> ayahs = database.queryForList(
                "select pk_id, surah_id, number_in_surah from ayah order by pk_id");
        StringBuilder json = new StringBuilder("{\"resource_group\":\"translations\",\"resource_id\":20,\"records\":[");
        int n = broken ? ayahs.size() - 1 : ayahs.size();
        for (int i = 0; i < n; i++) {
            Map<String, Object> a = ayahs.get(i);
            String key = a.get("surah_id") + ":" + a.get("number_in_surah");
            json.append(i == 0 ? "" : ",").append("{\"id\":").append(100_000 + i).append(",\"verse_key\":\"")
                    .append(key).append("\",\"text\":\"EN ").append(key).append("<sup foot_note=1>1</sup>\"}");
        }
        return json.append("]}").toString();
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
        e.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = e.getResponseBody()) {
            out.write(bytes);
        }
    }
}
