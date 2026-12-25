package io.github.omarsherifsayed.tajweed.business.dictionary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.dictionary.enums.DictionaryCategory;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryImport;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryManifest;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Proves the dictionary against a stand-in of its files: a book is kept whole after its checksum and counts, a broken
 * one is refused and its kept rows stay, a whole one is not read again; and what the endpoints answer. The texts are
 * written for this test only — they are not from any book.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DictionaryIntegrationTest {

    /** The first book's file: the second entry has no text and is left out. */
    private static final String FIRST = """
            [{"id":"aaa-1","root":"كتب","root_alt":"كبت","head":"كتب","text":"نص تجريبي أول عن الْكِتَابِ وطلب الورق","vol":1,"page":5,"chapter":"باب الباء"},
             {"id":"aaa-7","root":"هرث","head":"هرث","text":"","vol":1,"page":6,"chapter":"باب الباء"},
             {"id":"aaa-3","root":null,"head":"باب الكتاب","text":"مقدمة تجريبية فيها طلب العلم والكتاب في مقالة","vol":1,"page":7,"chapter":"باب التاء","section":true}]""";

    /** The second book's file: its second entry has no title and no page. */
    private static final String SECOND = """
            [{"id":"bbb-1","root":"كتب","root_inferred":true,"head":"الكُتَّابُ","text":"نص تجريبي ثان","vol":2,"page":1,"chapter":"باب"},
             {"id":"bbb-2","root":"قول","head":"","text":"القول علم بلا طلب، مقالة","vol":2,"chapter":"باب"}]""";

    /** The files the stand-in answers, by path. */
    private static final Map<String, String> FILES = new ConcurrentHashMap<>();

    /** The requests it answered. */
    private static final AtomicInteger REQUESTS = new AtomicInteger();

    /** The stand-in. */
    private static final HttpServer SERVER = start();

    /** The import. */
    @Autowired
    private DictionaryImport dictionaryImport;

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
        registry.add("tajweed.dictionary.base-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
    }

    /** Stops the stand-in. */
    @AfterAll
    static void stop() {
        SERVER.stop(0);
    }

    /** Begins with an empty dictionary and both files in place. */
    @BeforeEach
    void empty() {
        jdbcTemplate.update("delete from dictionary");
        jdbcTemplate.update("delete from content_sync where code = 'DICTIONARIES'");
        FILES.put("/c1/data/aaa/01.json", FIRST);
        FILES.put("/c1/data/bbb/01.json", SECOND);
        REQUESTS.set(0);
    }

    @Test
    @DisplayName("Books are kept whole, not read twice, and a file that changed is refused with the kept rows left")
    void imports() {
        // when
        int written = dictionaryImport.run(manifest("c1"));

        // then: every entry with a text
        assertThat(written).isEqualTo(4);
        assertThat(importStatus()).isEqualTo("OK");
        assertThat(jdbcTemplate.queryForList("select text from dictionary_entry order by pk_id", String.class))
                .contains("نص تجريبي أول عن الْكِتَابِ وطلب الورق").hasSize(4);
        assertThat(jdbcTemplate.queryForObject("select count(*) from dictionary_entry_root", Integer.class)).isEqualTo(4);

        // and: nothing is read again
        assertThat(dictionaryImport.run(manifest("c1"))).isZero();
        assertThat(REQUESTS).hasValue(2);

        // and: another commit whose file does not have the recorded checksum is refused
        FILES.put("/c2/data/aaa/01.json", FIRST.replace("تجريبي", "مغير"));
        assertThat(dictionaryImport.run(manifest("c2"))).isZero();
        assertThat(importStatus()).isEqualTo("FAILED");
        assertThat(jdbcTemplate.queryForObject("select count(*) from dictionary_entry", Integer.class)).isEqualTo(4);
    }

    @Test
    @DisplayName("An answer is kept in the browser only when every book is there")
    void keepsOnlyWhatIsWhole() throws Exception {
        // then: no books yet
        mockMvc.perform(get("/v1/dictionaries"))
                .andExpect(jsonPath("$.data.dictionaries.length()").value(0))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));

        // when
        dictionaryImport.run(manifest("c1"));

        // then
        mockMvc.perform(get("/v1/dictionaries"))
                .andExpect(jsonPath("$.data.dictionaries.length()").value(2))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=3600, public"));
    }

    @Test
    @DisplayName("A search answers by root, then by title, then inside the text, with the places marked")
    void searches() throws Exception {
        // given
        dictionaryImport.run(manifest("c1"));

        // then: the root first, in both books, then the text
        mockMvc.perform(get("/v1/dictionaries/search").param("q", "كَتَبَ"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.results[*].match", contains("ROOT", "ROOT")))
                .andExpect(jsonPath("$.data.results[0].roots", contains("كبت", "كتب")))
                .andExpect(jsonPath("$.data.results[1].rootInferred").value(true));
        mockMvc.perform(get("/v1/dictionaries/search").param("q", "الكتاب"))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.results[*].match", contains("HEAD", "TEXT", "TEXT")))
                .andExpect(jsonPath("$.data.results[1].marks[0].start").value(17))
                .andExpect(jsonPath("$.data.results[1].marks[0].end").value(27))
                .andExpect(jsonPath("$.data.counts[0].count").value(2))
                .andExpect(jsonPath("$.data.counts[1].count").value(1));

        // and: a sentence, then its words apart
        mockMvc.perform(get("/v1/dictionaries/search").param("q", "طلب العلم"))
                .andExpect(jsonPath("$.data.results[*].match", contains("TEXT", "WORDS")))
                .andExpect(jsonPath("$.data.results[0].number").value(3));

        // and: chosen books, pages, and the root behind an alef
        mockMvc.perform(get("/v1/dictionaries/search").param("q", "الكتاب").param("dictionaries", "bbb"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.counts[0].count").value(2));
        mockMvc.perform(get("/v1/dictionaries/search").param("q", "الكتاب").param("page", "1").param("size", "2"))
                .andExpect(jsonPath("$.data.results.length()").value(1));
        mockMvc.perform(get("/v1/dictionaries/search").param("q", "قال"))
                .andExpect(jsonPath("$.data.results[0].head").value("القول"))
                .andExpect(jsonPath("$.data.results[0].page").value(nullValue()));

        // and: inside the texts, an entry of the root the word comes from stands before the books' order
        mockMvc.perform(get("/v1/dictionaries/search").param("q", "المقالة"))
                .andExpect(jsonPath("$.data.results[*].match", contains("TEXT", "TEXT")))
                .andExpect(jsonPath("$.data.results[*].dictionary", contains("bbb", "aaa")));

        // and: nothing to search for
        mockMvc.perform(get("/v1/dictionaries/search").param("q", "abc '1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    @DisplayName("An entry is whole, with its neighbours and its root in every book; roots are listed by letter")
    void reads() throws Exception {
        // given
        dictionaryImport.run(manifest("c1"));

        // then
        mockMvc.perform(get("/v1/dictionaries"))
                .andExpect(jsonPath("$.data.dictionaries[*].code", contains("aaa", "bbb")))
                .andExpect(jsonPath("$.data.dictionaries[0].entryCount").value(2))
                .andExpect(jsonPath("$.data.dictionaries[0].category").value("GHARIB"))
                .andExpect(jsonPath("$.data.credit.terms").value("CC BY 4.0"));
        mockMvc.perform(get("/v1/dictionaries/aaa/entries/1").param("q", "الورق"))
                .andExpect(jsonPath("$.data.text").value("نص تجريبي أول عن الْكِتَابِ وطلب الورق"))
                .andExpect(jsonPath("$.data.marks.length()").value(1))
                .andExpect(jsonPath("$.data.previous").value(nullValue()))
                .andExpect(jsonPath("$.data.next.number").value(3))
                .andExpect(jsonPath("$.data.sameRoot[*].dictionary", contains("aaa", "bbb")));
        mockMvc.perform(get("/v1/dictionaries/aaa/entries/3"))
                .andExpect(jsonPath("$.data.section").value(true))
                .andExpect(jsonPath("$.data.marks.length()").value(0))
                .andExpect(jsonPath("$.data.sameRoot.length()").value(0));
        mockMvc.perform(get("/v1/dictionaries/aaa/entries/7").header("Accept-Language", "en"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_DICTIONARY_ENTRY"));
        mockMvc.perform(get("/v1/dictionaries/roots").param("letter", "ك"))
                .andExpect(jsonPath("$.data.roots[*].root", contains("كبت", "كتب")))
                .andExpect(jsonPath("$.data.roots[1].dictionaries").value(2))
                .andExpect(jsonPath("$.data.roots[1].first.dictionary").value("aaa"));
        mockMvc.perform(get("/v1/dictionaries/roots").param("letter", "ك").param("dictionary", "bbb"))
                .andExpect(jsonPath("$.data.roots.length()").value(1));
        mockMvc.perform(get("/v1/dictionaries/roots").param("letter", "x")).andExpect(status().isBadRequest());
    }

    /**
     * The import's last state.
     *
     * @return its status
     */
    private String importStatus() {
        return jdbcTemplate.queryForObject("select status from content_sync where code = 'DICTIONARIES'", String.class);
    }

    /**
     * A list of the two test books.
     *
     * @param commit the commit to read them at
     * @return the list
     */
    private static DictionaryManifest manifest(String commit) {
        return new DictionaryManifest("test", new DictionaryManifest.Source("test", "https://example.com", "test", "1",
                commit), List.of(book("aaa", 2, 3, FIRST), book("bbb", 2, 2, SECOND)));
    }

    /**
     * A test book of one file.
     *
     * @param code    its code
     * @param kept    the entries with a text
     * @param entries the entries in the file
     * @param file    the file
     * @return the book
     */
    private static DictionaryManifest.Book book(String code, int kept, int entries, String file) {
        try {
            String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(file.getBytes(StandardCharsets.UTF_8)));
            return new DictionaryManifest.Book(code, DictionaryCategory.GHARIB, "كتاب " + code, "TEST ONLY", 1, null, null, "https://example.com",
                    kept, List.of(new DictionaryManifest.BookFile("data/" + code + "/01.json", entries, sha)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Starts the stand-in.
     *
     * @return the server
     */
    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                REQUESTS.incrementAndGet();
                byte[] body = FILES.getOrDefault(exchange.getRequestURI().getPath(), "").getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(body.length == 0 ? 404 : 200, body.length == 0 ? -1 : body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
