package io.github.omarsherifsayed.tajweed.business.mosque;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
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
 * Proves the mosques (F46) against a stand-in Overpass: a square is asked once and kept; a building whose centre lies
 * in the next square is left to that square; a square with no mosque is kept as empty; a square that cannot be asked
 * and was never kept fails with {@code UNAVAILABLE_MOSQUES}; a malformed square with {@code INVALID_MOSQUE_CELL}.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MosqueIntegrationTest {

    /** How many queries the stand-in received. */
    private static final AtomicInteger QUERIES = new AtomicInteger();

    /** The stand-in Overpass. */
    private static final HttpServer SERVER = start();

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * Points the backend at the stand-in.
     *
     * @param registry the test's properties
     */
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("tajweed.osm.overpass-url",
                () -> "http://127.0.0.1:" + SERVER.getAddress().getPort() + "/api/interpreter");
    }

    /** Stops the stand-in. */
    @AfterAll
    static void stop() {
        SERVER.stop(0);
    }

    @Test
    @DisplayName("Asked once and kept; edge buildings left to their square; empty kept; failures and bad squares refused")
    void servesSquares() throws Exception {
        // when: Cairo's square, twice
        mockMvc.perform(get("/v1/mosques").param("cell", "60:62"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cell").value("60:62"))
                .andExpect(jsonPath("$.data.south").value(30.0))
                .andExpect(jsonPath("$.data.mosques.length()").value(2))
                .andExpect(jsonPath("$.data.mosques[0].osmType").value("node"))
                .andExpect(jsonPath("$.data.mosques[0].name").value("Al-Azhar Mosque"))
                .andExpect(jsonPath("$.data.mosques[0].nameAr").value("الجامع الأزهر"))
                .andExpect(jsonPath("$.data.mosques[1].osmType").value("way"))
                .andExpect(jsonPath("$.data.credit.name").value("© OpenStreetMap contributors"));
        mockMvc.perform(get("/v1/mosques").param("cell", "60:62")).andExpect(status().isOk());

        // then: one query; the building centred in the next square is not kept here
        assertThat(QUERIES.get()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM osm_mosque WHERE osm_id = 3", Integer.class))
                .isZero();

        // when / then: a square of sea is kept as empty and not asked again
        mockMvc.perform(get("/v1/mosques").param("cell", "0:0"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.mosques.length()").value(0));
        mockMvc.perform(get("/v1/mosques").param("cell", "0:0")).andExpect(status().isOk());
        assertThat(QUERIES.get()).isEqualTo(2);

        // when / then: Overpass fails for a square never kept
        mockMvc.perform(get("/v1/mosques").param("cell", "-10:-10"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("UNAVAILABLE_MOSQUES"));

        // when / then: a malformed square
        mockMvc.perform(get("/v1/mosques").param("cell", "Cairo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MOSQUE_CELL"));
    }

    /**
     * The stand-in: Cairo's square has a mapped mosque (a node), a building (a way with its centre) and a building
     * centred in the next square north; the square 0:0 has none; the square −10:−10 fails.
     *
     * @return the running server
     */
    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/interpreter", MosqueIntegrationTest::answer);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Answers a query.
     *
     * @param exchange the request
     * @throws IOException when the answer cannot be written
     */
    private static void answer(HttpExchange exchange) throws IOException {
        QUERIES.incrementAndGet();
        String query = URLDecoder.decode(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        String body;
        int status = 200;
        if (query.contains("(30.0,31.0,30.5,31.5)")) {
            body = """
                    {"elements":[
                     {"type":"node","id":1,"lat":30.0458,"lon":31.2627,"timestamp":"2024-01-02T03:04:05Z","user":"x",
                      "tags":{"amenity":"place_of_worship","religion":"muslim","name":"Al-Azhar Mosque","name:ar":"الجامع الأزهر"}},
                     {"type":"way","id":2,"center":{"lat":30.03,"lon":31.25},"tags":{"amenity":"place_of_worship"}},
                     {"type":"way","id":3,"center":{"lat":30.51,"lon":31.25},"tags":{"name":"next square"}},
                     {"type":"relation","id":4,"tags":{"name":"no centre"}}
                    ]}""";
        } else if (query.contains("(0.0,0.0,0.5,0.5)")) {
            body = "{\"elements\":[]}";
        } else {
            status = 504;
            body = "{}";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
