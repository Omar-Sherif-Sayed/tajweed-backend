package io.github.omarsherifsayed.tajweed.business.hadith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.hadith.scheduler.SunnahComSync;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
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
 * Proves the sunnah.com sync and the {@code /v1/hadith-collections} endpoints against a small local server that
 * answers like sunnah.com's API — with placeholder texts marked «TEST ONLY», never their content (their texts are never
 * in a repository). It proves: the key goes in the {@code X-API-Key} header; the pages of a list are followed; a
 * collection without books (404) is kept empty; chapters, hadiths, every language and every grade are stored as
 * received; two hadiths with one number are both kept; a hadith without a text is refused; the run pauses at the day's limit and keeps the day's count; the
 * endpoints give every text with its grades and its page on sunnah.com.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SunnahComSyncIntegrationTest {

    /** The key the local server expects — a placeholder, not sunnah.com's. */
    private static final String KEY = "test-key-not-real";

    /** The requests the local server received. */
    private static final AtomicInteger REQUESTS = new AtomicInteger();

    /** The local server answering like sunnah.com. */
    private static final HttpServer SERVER = start();

    /** Runs the sync. */
    @Autowired
    private SunnahComSync sync;

    /** Reads the database directly. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Sends requests to the application without a server. */
    @Autowired
    private MockMvc mockMvc;

    /**
     * Points the sync at the local server, with a key, no pause, no schedule and a daily limit of 10 requests (the first
     * run needs 8).
     *
     * @param registry the test's properties
     */
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("tajweed.sunnah-com.base-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
        registry.add("tajweed.sunnah-com.api-key", () -> KEY);
        registry.add("tajweed.sunnah-com.delay", () -> "0s");
        registry.add("tajweed.sunnah-com.cron", () -> "-");
        registry.add("tajweed.sunnah-com.daily-requests", () -> "10");
    }

    /**
     * Stops the local server.
     */
    @AfterAll
    static void stop() {
        SERVER.stop(0);
    }

    @Test
    @DisplayName("The sync stores collections, books, chapters, texts and grades as received, serves them, and pauses at the day's limit")
    void syncsServesAndPauses() throws Exception {
        assertThat(sync.isDue()).isTrue();
        int written = sync.run();

        assertThat(written).isEqualTo(4);
        assertThat(REQUESTS.get()).isEqualTo(8);
        assertThat(count("select count(*) from sunnah_collection")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForList("select name || ':' || has_books || ':' || has_chapters from sunnah_collection "
                + "order by position", String.class)).containsExactly("testa:true:true", "testb:false:false");
        assertThat(count("select count(*) from sunnah_collection_text")).isEqualTo(4);
        assertThat(count("select count(*) from sunnah_book")).isEqualTo(2);
        assertThat(count("select count(*) from sunnah_chapter")).isEqualTo(1);
        assertThat(count("select count(*) from sunnah_hadith")).isEqualTo(4);
        assertThat(count("select count(*) from sunnah_hadith where chapter_id is not null")).isEqualTo(2);
        assertThat(count("select count(*) from sunnah_hadith_text")).isEqualTo(5);
        assertThat(jdbcTemplate.queryForList("select hadith_number || '/' || occurrence from sunnah_hadith "
                + "order by book_id, position", String.class)).containsExactly("1/1", "2a/1", "3/1", "3/2");
        assertThat(count("select count(*) from sunnah_hadith_grade")).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject("select body from sunnah_hadith_text where urn = 101",
                String.class)).isEqualTo("<p>TEST ONLY — نص تجريبي، ليس حديثًا</p>");
        assertThat(jdbcTemplate.queryForObject("select status || ' ' || sync_token from content_sync "
                + "where code = 'SUNNAH_COM'", String.class)).isEqualTo("OK requests:" + today() + ":8");
        assertThat(sync.isDue()).isFalse();

        mockMvc.perform(get("/v1/hadith-collections"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collections.length()").value(1))
                .andExpect(jsonPath("$.data.collections[0].name").value("testa"))
                .andExpect(jsonPath("$.data.collections[0].titleAr").value("TEST ONLY — مصنف"))
                .andExpect(jsonPath("$.data.collections[0].hadithCount").value(4))
                .andExpect(jsonPath("$.data.credit.url").value("https://sunnah.com"));
        mockMvc.perform(get("/v1/hadith-collections/testa/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.books.length()").value(2))
                .andExpect(jsonPath("$.data.books[0].nameEn").value("TEST ONLY — book 1"))
                .andExpect(jsonPath("$.data.books[0].hadithCount").value(2));
        mockMvc.perform(get("/v1/hadith-collections/testa/books/1/hadiths"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.hadiths[0].number").value("1"))
                .andExpect(jsonPath("$.data.hadiths[0].chapterKey").value("1.00"))
                .andExpect(jsonPath("$.data.hadiths[0].texts[0].language").value("ar"))
                .andExpect(jsonPath("$.data.hadiths[0].texts[1].language").value("en"))
                .andExpect(jsonPath("$.data.hadiths[0].texts[1].grades[1].gradedBy").value("TEST ONLY — scholar 2"))
                .andExpect(jsonPath("$.data.hadiths[0].sourceUrl").value("https://sunnah.com/urn/201"))
                .andExpect(jsonPath("$.data.hadiths[1].number").value("2a"))
                .andExpect(jsonPath("$.data.hadiths[1].texts.length()").value(1))
                .andExpect(jsonPath("$.data.hadiths[1].sourceUrl").value("https://sunnah.com/urn/102"));
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "نَصّ تجريبي"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.counts[0].collection").value("testa"))
                .andExpect(jsonPath("$.data.hits[0].place.titleAr").value("TEST ONLY — مصنف"))
                .andExpect(jsonPath("$.data.hits[0].place.book.number").value("1"))
                .andExpect(jsonPath("$.data.hits[0].hadith.number").value("1"))
                .andExpect(jsonPath("$.data.hits[0].hadith.texts.length()").value(2))
                .andExpect(jsonPath("$.data.credit.url").value("https://sunnah.com"));
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "٣").param("collection", "testa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "3").param("collection", "testa").param("book", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "book 2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.books.length()").value(1))
                .andExpect(jsonPath("$.data.books[0].book.number").value("2"));
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "x").param("collection", "none"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_HADITH_COLLECTION"));
        // The narrations that list the Names are not among the made-up books: no list, not an error.
        mockMvc.perform(get("/v1/hadith-collections/names-of-allah"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lists").isEmpty());
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", " "))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/v1/hadith-collections/none/books"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_HADITH_COLLECTION"));
        mockMvc.perform(get("/v1/hadith-collections/testa/books/9/hadiths"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_HADITH_BOOK"));

        jdbcTemplate.update("update sunnah_collection set fetched_at = null");
        jdbcTemplate.update("update sunnah_book set fetched_at = null");
        jdbcTemplate.update("update content_sync set status = 'FAILED' where code = 'SUNNAH_COM'");
        assertThat(sync.isDue()).isTrue();
        sync.run();

        assertThat(REQUESTS.get()).isEqualTo(10);
        assertThat(jdbcTemplate.queryForObject("select status || ' ' || sync_token from content_sync "
                + "where code = 'SUNNAH_COM'", String.class)).isEqualTo("PAUSED requests:" + today() + ":10");
        assertThat(count("select count(*) from sunnah_hadith")).isEqualTo(4);
        assertThat(sync.isDue()).isFalse();
    }

    /**
     * Runs a counting query.
     *
     * @param sql a query returning one number
     * @return the number
     */
    private int count(String sql) {
        Integer n = jdbcTemplate.queryForObject(sql, Integer.class);
        return n == null ? 0 : n;
    }

    /**
     * Today in UTC, the day of the count.
     *
     * @return the date
     */
    private static String today() {
        return LocalDate.now(ZoneOffset.UTC).toString();
    }

    /**
     * Starts the local server. Collection {@code testa} has two books; book 1 has a chapter and two hadiths (1 in
     * Arabic and English with grades, 2a in Arabic only) and a third whose only text is empty; book 2 has two with the
     * same number.
     * Collection {@code testb} answers 404 for its books. The collections come in two pages.
     *
     * @return the server
     */
    private static HttpServer start() {
        String p = "?limit=100&page=";
        Map<String, String> answers = Map.ofEntries(
                Map.entry("/collections" + p + "1", page("[{\"name\":\"testa\",\"hasBooks\":\"yes\",\"hasChapters\":\"yes\","
                        + "\"collection\":[{\"lang\":\"en\",\"title\":\"TEST ONLY — collection\",\"shortIntro\":\"x\"},"
                        + "{\"lang\":\"ar\",\"title\":\"TEST ONLY — مصنف\",\"shortIntro\":\"\"}],\"totalHadith\":3,"
                        + "\"totalAvailableHadith\":3}]", 2)),
                Map.entry("/collections" + p + "2", page("[{\"name\":\"testb\",\"hasBooks\":\"no\",\"hasChapters\":\"no\","
                        + "\"collection\":[{\"lang\":\"en\",\"title\":\"TEST ONLY — b\"},{\"lang\":\"ar\",\"title\":\"ب\"}],"
                        + "\"totalHadith\":0,\"totalAvailableHadith\":0}]", null)),
                Map.entry("/collections/testa/books" + p + "1", page("[{\"bookNumber\":\"1\",\"book\":[{\"lang\":\"en\","
                        + "\"name\":\"TEST ONLY — book 1\"},{\"lang\":\"ar\",\"name\":\"TEST ONLY — كتاب ١\"}],"
                        + "\"hadithStartNumber\":1,\"hadithEndNumber\":2,\"numberOfHadith\":2},{\"bookNumber\":\"2\","
                        + "\"book\":[{\"lang\":\"en\",\"name\":\"TEST ONLY — book 2\"}],\"hadithStartNumber\":3,"
                        + "\"hadithEndNumber\":3,\"numberOfHadith\":1}]", null)),
                Map.entry("/collections/testa/books/1/chapters" + p + "1", page("[{\"bookNumber\":\"1\",\"chapterId\":"
                        + "\"1.00\",\"chapter\":[{\"lang\":\"en\",\"chapterNumber\":\"1\",\"chapterTitle\":\"TEST ONLY\","
                        + "\"intro\":null,\"ending\":null}]}]", null)),
                Map.entry("/collections/testa/books/1/hadiths" + p + "1", page("["
                        + hadith("1", "1.00", "{\"lang\":\"ar\",\"urn\":101,\"body\":\"<p>TEST ONLY — نص تجريبي، ليس حديثًا</p>\","
                                + "\"grades\":[{\"graded_by\":\"TEST ONLY\",\"grade\":\"TEST ONLY\"}]},{\"lang\":\"en\","
                                + "\"urn\":201,\"body\":\"TEST ONLY\",\"grades\":[{\"graded_by\":\"TEST ONLY — scholar 1\","
                                + "\"grade\":\"g\"},{\"graded_by\":\"TEST ONLY — scholar 2\",\"grade\":\"g\"}]}") + ","
                        + hadith("2a", "1.00", "{\"lang\":\"ar\",\"urn\":102,\"body\":\"TEST ONLY\",\"grades\":[]}") + ","
                        + hadith("2b", "1.00", "{\"lang\":\"ar\",\"urn\":103,\"body\":\"\",\"grades\":[]}") + "]", null)),
                Map.entry("/collections/testa/books/2/chapters" + p + "1", page("[]", null)),
                Map.entry("/collections/testa/books/2/hadiths" + p + "1", page("["
                        + hadith("3", "9.00", "{\"lang\":\"ar\",\"urn\":104,\"body\":\"TEST ONLY\",\"grades\":[]}") + ","
                        + hadith("3", "9.00", "{\"lang\":\"ar\",\"urn\":105,\"body\":\"TEST ONLY\",\"grades\":[]}") + "]",
                        null)));
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> answer(exchange, answers));
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Answers one request from the fixed answers: {@code 401} without the key, {@code 404} for an unknown path.
     *
     * @param exchange the request
     * @param answers  path and query → answer
     * @throws IOException if the answer cannot be written
     */
    private static void answer(HttpExchange exchange, Map<String, String> answers) throws IOException {
        REQUESTS.incrementAndGet();
        String query = exchange.getRequestURI().getRawQuery();
        String key = exchange.getRequestURI().getPath() + (query == null ? "" : "?" + query);
        boolean authorised = KEY.equals(exchange.getRequestHeaders().getFirst("X-API-Key"));
        String body = authorised ? answers.get(key) : null;
        byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(!authorised ? 401 : body == null ? 404 : 200, body == null ? -1 : bytes.length);
        if (body != null) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }
        exchange.close();
    }

    /**
     * A page shaped like sunnah.com's lists.
     *
     * @param data the items, as a JSON array
     * @param next the next page, or {@code null}
     * @return the JSON
     */
    private static String page(String data, Integer next) {
        return "{\"data\":" + data + ",\"total\":0,\"limit\":100,\"previous\":null,\"next\":" + next + "}";
    }

    /**
     * A hadith shaped like sunnah.com's.
     *
     * @param number  its number
     * @param chapter its chapter's id
     * @param texts   its language items, as JSON objects
     * @return the JSON
     */
    private static String hadith(String number, String chapter, String texts) {
        return "{\"collection\":\"testa\",\"bookNumber\":\"1\",\"chapterId\":\"" + chapter + "\",\"hadithNumber\":\""
                + number + "\",\"hadith\":[" + texts + "]}";
    }
}
