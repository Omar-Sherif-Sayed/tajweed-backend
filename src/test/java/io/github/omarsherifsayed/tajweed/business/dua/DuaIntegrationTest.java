package io.github.omarsherifsayed.tajweed.business.dua;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import db.migration.V1_14_2__CorrectDuas;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.flywaydb.core.api.migration.Context;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Proves the duas (F23), the ruqyah (F38) and the Names of Allah (F39) as V1_14_1 and V1_15_1 stored them and the endpoints serve them: every mark
 * with its footnote, every ﴿ ﴾ with its passage from the Tanzil text, the 149 duas in the book's own numbers, the
 * headings told apart, the counts in the book's own words; an unknown book or chapter refused.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DuaIntegrationTest {

    /** A footnote mark. */
    private static final Pattern MARK = Pattern.compile("⟦(\\d+:\\d+)⟧");

    /** The address of the duas' chapters. */
    private static final String DUA = "/v1/duas/books/DUA_KITAB_SUNNAH/chapters/";

    /** The address of the ruqyah's chapters. */
    private static final String RUQYAH = "/v1/duas/books/RUQYAH_KITAB_SUNNAH/chapters/";

    /** A different client address for each request, so that the requests stay under the per-address limit. */
    private static final AtomicInteger CLIENT = new AtomicInteger();

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("The imports wrote the three books whole, their counts and their source rows")
    void imported() {
        // when / then
        assertThat(count("dua_book")).isEqualTo(3);
        assertThat(count("dua_chapter")).isEqualTo(6 + 19 + 83);
        assertThat(count("dua_item")).isEqualTo(215 + 170 + 564);
        assertThat(count("dua_footnote")).isEqualTo(165 + 133 + 592);
        assertThat(count("dua_quran_passage")).isEqualTo(53 + 29 + 373);
        assertThat(count("dua_name")).isEqualTo(99);
        assertThat(count("dua_item where repeat_count is not null")).isEqualTo(3);
        assertThat(count("content_source c join dua_book b on b.code = c.code and b.sha256 = c.sha256")).isEqualTo(3);
    }

    @Test
    @DisplayName("Every chapter of the three books: each mark with its footnote, each ﴿ ﴾ with its passage")
    void everyChapter() throws Exception {
        // given
        JsonNode books = data("/v1/duas/books").get("books");
        assertThat(books).hasSize(3);
        assertThat(books.get(0).get("source").get("kind").asString()).isEqualTo("DUA");
        assertThat(books.get(1).get("source").get("kind").asString()).isEqualTo("RUQYAH");
        assertThat(books.get(2).get("source").get("kind").asString()).isEqualTo("NAMES");
        int footnotes = 0;
        int passages = 0;
        for (JsonNode book : books) {
            String code = book.get("source").get("code").asString();
            for (JsonNode c : book.get("chapters")) {
                // when
                JsonNode chapter = data("/v1/duas/books/" + code + "/chapters/" + c.get("number").asInt());
                // then
                if (!chapter.get("intro").isNull()) {
                    footnotes += checkText(chapter.get("intro"));
                    passages += chapter.get("intro").get("quran").size();
                }
                int numbered = 0;
                for (JsonNode i : chapter.get("items")) {
                    footnotes += checkText(i.get("body"));
                    passages += i.get("body").get("quran").size();
                    assertThat(i.get("body").get("text").asString()).doesNotContain("§");
                    numbered += i.get("number").isNull() ? 0 : 1;
                }
                assertThat(numbered).isEqualTo(c.get("itemCount").asInt());
            }
        }
        assertThat(footnotes).isEqualTo(298 + 592);
        assertThat(passages).isEqualTo(82 + 373);
    }

    @Test
    @DisplayName("The 149 duas in the book's order: 48 from the Quran, their words from the Tanzil text")
    void duas() throws Exception {
        // when
        JsonNode items = data(DUA + 6).get("items");
        // then
        int number = 0;
        int fromQuran = 0;
        for (JsonNode i : items) {
            if (!i.get("number").isNull()) {
                assertThat(i.get("number").asInt()).isEqualTo(++number);
                fromQuran += i.get("body").get("quran").isEmpty() ? 0 : 1;
            }
        }
        assertThat(number).isEqualTo(149);
        assertThat(fromQuran).isEqualTo(48);
        // the first is al-Fatihah whole; the second is the end of 2:127; the 33rd's footnote names 25:74
        assertThat(items.get(1).get("body").get("quran").get(0).get("ayahs")).hasSize(7);
        JsonNode second = items.get(2).get("body").get("quran").get(0).get("ayahs").get(0);
        assertThat(second.get("fromStart").asBoolean()).isFalse();
        assertThat(ayah(2, 127)).endsWith(second.get("text").asString());
        assertThat(second.get("text").asString()).startsWith("رَبَّنَا");
        assertThat(items.get(33).get("body").get("quran").get(0).get("ayahFrom").asInt()).isEqualTo(74);
        // 66:8, where the Uthmani text joins «يا أيها»: its words are counted in the Uthmani text
        JsonNode light = items.get(47).get("body").get("quran").get(0).get("ayahs").get(0);
        assertThat(light.get("text").asString()).startsWith("رَبَّنَآ أَتْمِمْ");
        assertThat(ayah(66, 8)).endsWith(light.get("text").asString());
    }

    @Test
    @DisplayName("V1_14_2 brings a database imported before the corrections to the corrected files")
    void corrects() throws Exception {
        // given: dua 127 and the checksum as they were imported at first
        String word = "اللَّهُمَّ قَاتِلِ الْكَفَرَةَ الَّذِينَ أُوتُوا الْكِتَابَ";
        String text = "select text from dua_item where number_in_book = 127";
        String corrected = jdbcTemplate.queryForObject(text, String.class);
        assertThat(corrected).contains(word);
        jdbcTemplate.update("update dua_item set text = replace(text, ?, 'x') where number_in_book = 127", word);
        jdbcTemplate.update("update dua_book set sha256 = repeat('0', 64) where pk_id < 3");
        // when
        jdbcTemplate.execute((Connection connection) -> {
            Context context = mock(Context.class);
            when(context.getConnection()).thenReturn(connection);
            try {
                new V1_14_2__CorrectDuas().migrate(context);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
        // then
        assertThat(jdbcTemplate.queryForObject(text, String.class)).isEqualTo(corrected);
        assertThat(count("content_source c join dua_book b on b.code = c.code and b.sha256 = c.sha256")).isEqualTo(3);
    }

    @Test
    @DisplayName("The ruqyah: the book's headings told apart, the ayahs of the sihr whole, a count in its own words")
    void ruqyah() throws Exception {
        // when
        JsonNode items = data(RUQYAH + 2).get("items");
        // then
        assertThat(items.get(1).get("heading").asBoolean()).isTrue();
        assertThat(items.get(1).get("body").get("text").asString()).startsWith("الْقِسْمُ الأَوَّلُ");
        assertThat(items.get(2).get("heading").asBoolean()).isFalse();
        assertThat(items.get(11).get("body").get("quran").get(0).get("ayahs").get(0).get("text").asString())
                .isEqualTo(ayah(2, 255));
        assertThat(items.get(21).get("repeatCount").asInt()).isEqualTo(7);
        assertThat(items.get(21).get("body").get("text").asString())
                .contains(items.get(21).get("repeatText").asString());
        assertThat(data(RUQYAH + 1).get("previous").isNull()).isTrue();
        assertThat(data(RUQYAH + 19).get("next").isNull()).isTrue();
    }

    @Test
    @DisplayName("The 99 Names in the book's numbers, each in the title of the chapter that explains it")
    void names() throws Exception {
        // when
        JsonNode books = data("/v1/duas/books").get("books");
        // then
        assertThat(books.get(0).get("names")).isEmpty();
        assertThat(books.get(1).get("names")).isEmpty();
        JsonNode book = books.get(2);
        assertThat(book.get("names")).hasSize(99);
        for (int i = 0; i < 99; i++) {
            JsonNode name = book.get("names").get(i);
            assertThat(name.get("number").asInt()).isEqualTo(i + 1);
            assertThat(book.get("chapters").get(name.get("chapter").asInt() - 1).get("title").asString())
                    .contains(name.get("name").asString());
        }
        // the entry of 59:24's Names; its ayah is the Tanzil text's
        JsonNode chapter = data("/v1/duas/books/ASMA_SHARH/chapters/" + book.get("names").get(68).get("chapter").asInt());
        assertThat(chapter.get("items").get(0).get("body").get("quran").get(0).get("surah").asInt()).isEqualTo(59);
    }

    @Test
    @DisplayName("An unknown book or chapter answers 404 NOT_FOUND_DUA_CHAPTER")
    void unknown() throws Exception {
        for (String path : new String[] {DUA + 7, DUA + 0, "/v1/duas/books/NONE/chapters/1"}) {
            // when / then
            mockMvc.perform(get(path).with(DuaIntegrationTest::newClient))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND_DUA_CHAPTER"));
        }
    }

    /**
     * Checks that a text's marks and its footnotes match one to one, in order, and its ﴿ ﴾ and passages too.
     *
     * @param body the text's answer
     * @return how many footnotes it has
     */
    private static int checkText(JsonNode body) {
        String text = body.get("text").asString();
        Matcher m = MARK.matcher(text);
        int k = 0;
        while (m.find()) {
            assertThat(body.get("footnotes").get(k++).get("mark").asString()).isEqualTo(m.group(1));
        }
        assertThat(body.get("footnotes")).hasSize(k);
        long open = text.chars().filter(ch -> ch == '﴿').count();
        assertThat(body.get("quran")).hasSize((int) open);
        for (int i = 0; i < open; i++) {
            assertThat(body.get("quran").get(i).get("occurrence").asInt()).isEqualTo(i + 1);
        }
        return k;
    }

    /**
     * An answer's {@code data}.
     *
     * @param path the endpoint
     * @return its data
     * @throws Exception if the request fails or does not answer 200
     */
    private JsonNode data(String path) throws Exception {
        String body = mockMvc.perform(get(path).with(DuaIntegrationTest::newClient)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonMapper.builder().build().readTree(body).get("data");
    }

    /**
     * Gives a request a client address of its own.
     *
     * @param request the request
     * @return the same request
     */
    private static MockHttpServletRequest newClient(MockHttpServletRequest request) {
        int n = CLIENT.incrementAndGet();
        request.setRemoteAddr("10.9." + n / 250 + "." + n % 250);
        return request;
    }

    /**
     * An ayah's Tanzil text as stored.
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @return its text
     */
    private String ayah(int surah, int ayah) {
        return jdbcTemplate.queryForObject("select text_uthmani from ayah where surah_id = ? and number_in_surah = ?",
                String.class, surah, ayah);
    }

    /**
     * A table's rows.
     *
     * @param table the table
     * @return its count
     */
    private int count(String table) {
        return jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class);
    }
}
