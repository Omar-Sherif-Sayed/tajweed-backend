package io.github.omarsherifsayed.tajweed.business.reciter;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.reciter.scheduler.WordTimingSync;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Proves the sync of the words' times against a small local server that answers like the Quran Foundation's Content Sync, with times made from the
 * count of our own words, never theirs: three recitations stored word by word, an ayah with a missing word or with two words at one time left out
 * whole, a change of one ayah applied from the stored token, a deleted record that starts again from a bootstrap, and a poor snapshot refused while
 * the stored times stay.
 */
@Tag("integration")
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class WordTimingSyncIntegrationTest {

    /** The address of a snapshot. */
    private static final Pattern SNAPSHOT = Pattern.compile("/content/api/v4/resources/snapshots/recitations/(\\d+)");

    /** Whether a snapshot holds a few ayahs only. */
    private static final AtomicBoolean POOR = new AtomicBoolean();

    /** The local server. */
    private static final HttpServer SERVER = start();

    /** The database, for the server to count the words of our text. */
    private static JdbcTemplate database;

    /** Runs the sync. */
    @Autowired
    private WordTimingSync sync;

    /** Reads the database directly. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * Points the client at the local server with test credentials.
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

    /** Stops the local server. */
    @AfterAll
    static void stop() {
        SERVER.stop(0);
    }

    @Test
    @DisplayName("Every word of three recitations; a doubtful ayah left out whole; a change, a deletion and a poor snapshot")
    void keepsTheTimes() {
        database = jdbcTemplate;
        assertThat(sync.isDue()).isTrue();

        int written = sync.run();

        int words = count("select count(*) from ayah_word_timing");
        assertThat(written).isEqualTo(words).isGreaterThan(200_000);
        assertThat(token()).isEqualTo("token-1");
        assertThat(jdbcTemplate.queryForList("select distinct recitation_id from ayah_word_timing order by 1", Integer.class)).containsExactly(1, 10, 30);
        assertThat(times(1)).containsExactly("1:100-190", "2:200-290", "3:300-390");
        // the basmala before the first ayah of a surah, and the signs of stopping, are no words of it
        assertThat(count("select count(*) from ayah_word_timing where recitation_id = 1 and surah_id = 2 and ayah_number = 1")).isEqualTo(1);
        assertThat(count("select count(*) from ayah_word_timing where recitation_id = 1 and surah_id = 2 and ayah_number = 2")).isEqualTo(7);
        assertThat(count("select count(*) from ayah_word_timing where surah_id = 112 and ayah_number in (2, 3)")).isZero();
        assertThat(sync.isDue()).isFalse();

        // a change of one ayah of their recitation 12, ours 30
        assertThat(sync.run()).isEqualTo(3);
        assertThat(token()).isEqualTo("token-2");
        assertThat(times(30)).containsExactly("1:150-240", "2:250-340", "3:350-440");
        assertThat(times(1)).containsExactly("1:100-190", "2:200-290", "3:300-390");
        assertThat(count("select count(*) from ayah_word_timing")).isEqualTo(words);

        // a deleted record: everything again
        assertThat(sync.run()).isEqualTo(words);
        assertThat(token()).isEqualTo("token-1");
        assertThat(times(30)).containsExactly("1:100-190", "2:200-290", "3:300-390");

        // a poor snapshot
        POOR.set(true);
        jdbcTemplate.update("update content_sync set sync_token = null where code = ?", WordTimingSync.CODE);
        assertThat(sync.run()).isZero();
        assertThat(count("select count(*) from ayah_word_timing")).isEqualTo(words);
        assertThat(jdbcTemplate.queryForObject("select status from content_sync where code = ?", String.class, WordTimingSync.CODE)).isEqualTo("FAILED");
        assertThat(sync.isDue()).isTrue();
    }

    /**
     * The stored sync token.
     *
     * @return the token
     */
    private String token() {
        return jdbcTemplate.queryForObject("select sync_token from content_sync where code = ?", String.class, WordTimingSync.CODE);
    }

    /**
     * The times of 108:1.
     *
     * @param recitation our recitation
     * @return each word with its start and its end
     */
    private List<String> times(int recitation) {
        return jdbcTemplate.queryForList("select word || ':' || start_ms || '-' || end_ms from ayah_word_timing "
                + "where recitation_id = ? and surah_id = 108 and ayah_number = 1 order by word", String.class, recitation);
    }

    /**
     * Runs a query that returns one number.
     *
     * @param sql the query
     * @return the number
     */
    private int count(String sql) {
        Integer n = jdbcTemplate.queryForObject(sql, Integer.class);
        return n == null ? 0 : n;
    }

    /**
     * Starts the local server.
     *
     * @return the server
     */
    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/oauth2/token", e -> write(e, "{\"access_token\":\"test-token\",\"token_type\":\"bearer\",\"expires_in\":3600}"));
            server.createContext("/content", WordTimingSyncIntegrationTest::content);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Answers the Content Sync requests.
     *
     * @param e the request
     * @throws IOException if the answer cannot be written
     */
    private static void content(HttpExchange e) throws IOException {
        String query = e.getRequestURI().getRawQuery() == null ? "" : e.getRequestURI().getRawQuery();
        Matcher snapshot = SNAPSHOT.matcher(e.getRequestURI().getPath());
        if (snapshot.matches()) {
            write(e, snapshot(snapshot.group(1)));
        } else if (!query.contains("resources=recitations%3A2%2C9%2C12&")) {
            throw new IOException("unexpected " + e.getRequestURI());
        } else if (query.contains("bootstrap=true")) {
            write(e, "{\"sync\":{\"has_more\":false,\"next_sync_token\":\"token-1\",\"mutations\":[" + Stream.of("2", "9", "12")
                    .map(id -> "{\"type\":\"RESOURCE_CREATE\",\"resource_group\":\"recitations\",\"resource_id\":" + id
                            + ",\"snapshot_url\":\"/api/v4/resources/snapshots/recitations/" + id + "\"}")
                    .collect(Collectors.joining(",")) + "]}}");
        } else if (query.contains("sync_token=token-1")) {
            write(e, "{\"sync\":{\"has_more\":false,\"next_sync_token\":\"token-2\",\"mutations\":[{\"type\":\"ROW_UPDATE\","
                    + "\"resource_group\":\"recitations\",\"resource_id\":12,\"record_type\":\"audio_file\",\"record_key\":\"1\",\"data\":"
                    + file(108, 1, 3, 50) + "}]}}");
        } else {
            write(e, "{\"sync\":{\"has_more\":false,\"next_sync_token\":\"token-3\",\"mutations\":[{\"type\":\"ROW_DELETE\","
                    + "\"resource_group\":\"recitations\",\"resource_id\":12,\"record_type\":\"audio_file\",\"record_key\":\"1\",\"data\":null}]}}");
        }
    }

    /**
     * A recitation: a file for each ayah, and one of a whole surah, which is not ours to keep.
     *
     * @param id its id
     * @return the JSON
     */
    private static String snapshot(String id) {
        List<Map<String, Object>> ayahs = database.queryForList("select surah_id s, number_in_surah n, text_uthmani t, basmala_word_count b "
                + "from ayah order by pk_id limit ?", POOR.get() ? 100 : 6236);
        return "{\"resource_id\":" + id + ",\"records\":[{\"record_type\":\"chapter_audio_file\",\"id\":1,\"chapter_id\":1},"
                + ayahs.stream().map(a -> file(((Number) a.get("s")).intValue(), ((Number) a.get("n")).intValue(),
                        (int) Arrays.stream(((String) a.get("t")).split(" ")).filter(w -> w.length() > 1).count() - ((Number) a.get("b")).intValue(), 0))
                .collect(Collectors.joining(",")) + "]}";
    }

    /**
     * An ayah's record: a word every tenth of a second, the numbers written as texts, as some of theirs are; 112:2 misses its last word, and two
     * words of 112:3 begin together.
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @param words how many words it has
     * @param shift how much later every word is
     * @return the JSON
     */
    private static String file(int surah, int ayah, int words, int shift) {
        int last = surah == 112 && ayah == 2 ? words - 1 : words;
        String segments = IntStream.rangeClosed(1, last).mapToObj(w -> {
            int start = (surah == 112 && ayah == 3 && w == 2 ? 1 : w) * 100 + shift;
            return "[\"" + (w - 1) + "\",\"" + w + "\",\"" + start + "\",\"" + (start + 90) + "\"]";
        }).collect(Collectors.joining(","));
        return "{\"record_type\":\"audio_file\",\"id\":1,\"verse_key\":\"" + surah + ":" + ayah + "\",\"segments\":[" + segments + "]}";
    }

    /**
     * Writes an answer.
     *
     * @param e    the request
     * @param body the JSON
     * @throws IOException if it cannot be written
     */
    private static void write(HttpExchange e, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        e.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = e.getResponseBody()) {
            out.write(bytes);
        }
    }
}
