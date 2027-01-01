package io.github.omarsherifsayed.tajweed.business.meaning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.meaning.scheduler.EntryAyahImport;
import io.github.omarsherifsayed.tajweed.business.meaning.scheduler.WordMeaningManifest;
import io.github.omarsherifsayed.tajweed.business.meaning.scheduler.WordMeaningSync;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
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
 * Proves the meanings of the ayahs' words against a stand-in QuranEnc and a small book written for this test: kept as received, an
 * incomplete answer refused, the version shown only with its own text, and an entry under its ayah only when its phrase is there.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AyahMeaningIntegrationTest {

    /** The stand-in's texts by «surah:ayah», written for this test. */
    private static final Map<String, String> TEXTS = new ConcurrentHashMap<>();

    /** How many ayahs each surah has. */
    private static final Map<Integer, Integer> SURAHS = new ConcurrentHashMap<>();

    /** The surah the stand-in answers without its last ayah, or 0. */
    private static final AtomicInteger BROKEN = new AtomicInteger();

    /** The stand-in. */
    private static final HttpServer SERVER = start();

    /** Reads QuranEnc's book. */
    @Autowired
    private WordMeaningSync sync;

    /** Finds the entries' ayahs. */
    @Autowired
    private EntryAyahImport entries;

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
    @DisplayName("Both books under their ayahs, as received; an ayah without a meaning gives no book")
    void keepsAndServes() throws Exception {
        // given
        jdbcTemplate.query("select pk_id, ayah_count from surah", rs -> {
            SURAHS.put(rs.getInt(1), rs.getInt(2));
        });
        String text = "كلمةٌ: معنى أول، وفيه: نقطتان.\\nثانيةٌ: معنى آخر.";
        TEXTS.put("2:2", text);

        // when: not the reviewed text
        assertThat(sync.run(book("other"))).isEqualTo(1);

        // then: kept as received, without a version
        assertThat(jdbcTemplate.queryForObject("select text from ayah_word_meaning", String.class))
                .isEqualTo(text.replace("\\n", "\n"));
        mockMvc.perform(get("/v1/surahs/2/ayahs/2/meanings").header("Accept-Language", "en"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.data.books.length()").value(1))
                .andExpect(jsonPath("$.data.books[0].code").value("seraj"))
                .andExpect(jsonPath("$.data.books[0].version").isEmpty())
                .andExpect(jsonPath("$.data.books[0].credit.name").value("QuranEnc.com"))
                .andExpect(jsonPath("$.data.books[0].meanings.length()").value(2))
                .andExpect(jsonPath("$.data.books[0].meanings[0].phrase").value("كلمةٌ"))
                .andExpect(jsonPath("$.data.books[0].meanings[0].meaning").value("معنى أول، وفيه: نقطتان."))
                .andExpect(jsonPath("$.data.books[0].meanings[0].entry").isEmpty());
        mockMvc.perform(get("/v1/surahs/2/ayahs/3/meanings"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.books.length()").value(0));
        mockMvc.perform(get("/v1/surahs/1/ayahs/8/meanings")).andExpect(status().isNotFound());

        // when: the text is the reviewed one
        jdbcTemplate.update("update content_sync set sync_token = ? where code = ?",
                WordMeaningManifest.read().quranEnc().sha256(), WordMeaningSync.CODE);

        // then: its version is shown
        mockMvc.perform(get("/v1/surahs/2/ayahs/2/meanings")).andExpect(jsonPath("$.data.books[0].version").value("1.0.1"));

        // when: looked at again too soon, then later with an ayah missing
        TEXTS.put("2:3", "ثالثةٌ: معنى.");
        assertThat(sync.run(book("other"))).isZero();
        assertThat(runStatus(WordMeaningSync.CODE)).isEqualTo("OK");
        jdbcTemplate.update("update content_sync set last_success_at = now() - interval '31 days' where code = ?",
                WordMeaningSync.CODE);
        BROKEN.set(114);
        assertThat(sync.run(book("other"))).isZero();

        // then: the kept rows stay
        assertThat(runStatus(WordMeaningSync.CODE)).isEqualTo("FAILED");
        assertThat(rows("ayah_word_meaning")).isEqualTo(1);

        // when: whole again
        BROKEN.set(0);
        assertThat(sync.run(book("other"))).isEqualTo(2);

        // given: a small book — two phrases that are in their ayahs, one over two ayahs, one that is not there, one without a number
        jdbcTemplate.update("insert into dictionary (code, title, author, death_year_hijri, source_url, entry_count, position, category) "
                + "values ('studytest', 'كتاب', 'مؤلف', 1, 'https://example.com', 5, 999, 'GHARIB')");
        entry(1, "لا رَيْبَ", "سورة البقرة: 2");
        entry(2, "كُفُوًا أَحَدٌ", "سورة التجربة: 4");
        entry(3, "رَبِّ الْعَالَمِينَ * الرَّحْمَنِ", "سورة الفاتحة: 2، 3");
        entry(4, "ليس فيها", "سورة البقرة: 2");
        entry(5, "بلا رقم", "سورة البقرة");

        // when: the counts are not the reviewed ones
        assertThat(entries.run(new WordMeaningManifest.EntryBook("studytest", 4, 4, Map.of("التجربة", 112)))).isZero();

        // then: nothing is kept
        assertThat(runStatus(EntryAyahImport.CODE)).isEqualTo("FAILED");
        assertThat(rows("dictionary_entry_ayah")).isZero();

        // when
        assertThat(entries.run(new WordMeaningManifest.EntryBook("studytest", 4, 3, Map.of("التجربة", 112)))).isEqualTo(3);

        // then: three entries, one of them in two ayahs
        assertThat(rows("dictionary_entry_ayah")).isEqualTo(4);
        mockMvc.perform(get("/v1/surahs/2/ayahs/2/meanings"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("max-age")))
                .andExpect(jsonPath("$.data.books.length()").value(2))
                .andExpect(jsonPath("$.data.books[1].title").value("كتاب"))
                .andExpect(jsonPath("$.data.books[1].meanings.length()").value(1))
                .andExpect(jsonPath("$.data.books[1].meanings[0].phrase").value("لا رَيْبَ"))
                .andExpect(jsonPath("$.data.books[1].meanings[0].meaning").value("نص 1"))
                .andExpect(jsonPath("$.data.books[1].meanings[0].entry").value(1));
        mockMvc.perform(get("/v1/surahs/1/ayahs/3/meanings"))
                .andExpect(jsonPath("$.data.books.length()").value(1))
                .andExpect(jsonPath("$.data.books[0].meanings[0].entry").value(3));

        // when: the book leaves the dictionary, its places leave with it
        jdbcTemplate.update("delete from dictionary where code = 'studytest'");
        assertThat(rows("dictionary_entry_ayah")).isZero();
        jdbcTemplate.update("delete from ayah_word_meaning");
        jdbcTemplate.update("delete from content_sync where code in (?, ?)", WordMeaningSync.CODE, EntryAyahImport.CODE);
    }

    /**
     * QuranEnc's book with another checksum.
     *
     * @param sha256 the checksum
     * @return the book
     */
    private static WordMeaningManifest.QuranEncBook book(String sha256) {
        return new WordMeaningManifest.QuranEncBook("arabic_seraj", "seraj", "t", "9", "", "", "https://example.com", sha256, 1);
    }

    /**
     * Adds an entry to the test's book.
     *
     * @param number  its number
     * @param head    the phrase
     * @param chapter its chapter
     */
    private void entry(int number, String head, String chapter) {
        jdbcTemplate.update("insert into dictionary_entry (dictionary_id, source_number, position, head, text, volume, chapter, "
                + "search_vector) select pk_id, ?, ?, ?, ?, 1, ?, ''::tsvector from dictionary where code = 'studytest'",
                number, number, head, "نص " + number, chapter);
    }

    /**
     * How a run ended.
     *
     * @param code its code
     * @return the status
     */
    private String runStatus(String code) {
        return jdbcTemplate.queryForObject("select status from content_sync where code = ?", String.class, code);
    }

    /**
     * How many rows a table has.
     *
     * @param table the table
     * @return the count
     */
    private int rows(String table) {
        Integer count = jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class);
        return count == null ? 0 : count;
    }

    /**
     * Starts the stand-in.
     *
     * @return the server
     */
    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/v1/translation/sura/arabic_seraj/", AyahMeaningIntegrationTest::answer);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Answers a surah: every ayah, most of them empty.
     *
     * @param e the request
     * @throws IOException if the answer cannot be written
     */
    private static void answer(HttpExchange e) throws IOException {
        String path = e.getRequestURI().getPath();
        int surah = Integer.parseInt(path.substring(path.lastIndexOf('/') + 1));
        int last = SURAHS.get(surah) - (BROKEN.get() == surah ? 1 : 0);
        StringBuilder json = new StringBuilder("{\"result\":[");
        for (int aya = 1; aya <= last; aya++) {
            json.append(aya == 1 ? "" : ",").append("{\"id\":\"1\",\"sura\":\"").append(surah).append("\",\"aya\":\"").append(aya)
                    .append("\",\"translation\":\"").append(TEXTS.getOrDefault(surah + ":" + aya, "")).append("\",\"footnotes\":\"\"}");
        }
        byte[] bytes = json.append("]}").toString().getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().add("Content-Type", "application/json");
        e.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = e.getResponseBody()) {
            out.write(bytes);
        }
    }
}
