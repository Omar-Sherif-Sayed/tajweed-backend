package io.github.omarsherifsayed.tajweed.business.adhkar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
 * Proves «حصن المسلم» (F12, F29) as the import V1_7_1 stored it and the endpoints serve it: every part, mark and
 * passage in place; a Quran passage given from the Tanzil text, cut to the quoted words; the counts in the book's own
 * words; sunnah.com's page for every dhikr; the 52 virtues; an unknown part refused.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AdhkarIntegrationTest {

    /** A footnote mark. */
    private static final Pattern MARK = Pattern.compile("⟦(\\d+:\\d+)⟧");

    /** A different client address for each request, so that the 135 requests stay under the per-address limit. */
    private static final AtomicInteger CLIENT = new AtomicInteger();

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("The import wrote the whole book, its counts and its two source rows")
    void imported() {
        // when / then
        assertThat(count("hisn_chapter")).isEqualTo(134);
        assertThat(count("hisn_item")).isEqualTo(267);
        assertThat(count("hisn_footnote")).isEqualTo(314);
        assertThat(count("hisn_quran_passage")).isEqualTo(27);
        assertThat(count("hisn_virtue")).isEqualTo(52);
        assertThat(jdbcTemplate.queryForObject("select count(*) from hisn_item where repeat_count is not null",
                Integer.class)).isEqualTo(22);
        assertThat(jdbcTemplate.queryForObject("select count(*) from content_source where code like 'HISN_ALMUSLIM%'",
                Integer.class)).isEqualTo(2);
    }

    @Test
    @DisplayName("The search finds a dhikr without its tashkeel, whole with its footnotes; a mark's digits are no words")
    void search() throws Exception {
        // given: the first dhikr of the book, a word of it without its tashkeel
        JsonNode first = data("/v1/adhkar/chapters/1").get("items").get(0);
        // when
        JsonNode found = data("/v1/adhkar/search?size=50&q=النشور");
        // then
        assertThat(found.get("total").asInt()).isPositive().isEqualTo(found.get("counts").get(0).get("count").asInt());
        assertThat(found.get("counts").get(0).get("book").asString()).isEqualTo("HISN_ALMUSLIM");
        JsonNode hit = found.get("hits").get(0);
        assertThat(hit.get("number").asInt()).isEqualTo(1);
        assertThat(hit.get("chapter").asInt()).isEqualTo(1);
        assertThat(hit.get("body")).isEqualTo(first.get("body"));
        assertThat(data("/v1/adhkar/search?q=13").get("total").asInt()).isZero();
        mockMvc.perform(get("/v1/adhkar/search").param("q", " ")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Every part: each mark with its footnote, each ﴿ ﴾ with its passage, every dhikr with sunnah.com")
    void everyPart() throws Exception {
        // given
        JsonNode chapters = data("/v1/adhkar/chapters").get("chapters");
        assertThat(chapters).hasSize(134);
        assertThat(chapters.get(0).get("number").asInt()).isEqualTo(-1);
        assertThat(chapters.get(1).get("title").asString()).isEqualTo("فَضْلُ الذِّكِر");
        int items = 0;
        int footnotes = 0;
        int passages = 0;
        for (JsonNode c : chapters) {
            // when
            JsonNode chapter = data("/v1/adhkar/chapters/" + c.get("number").asInt());
            // then
            if (!chapter.get("intro").isNull()) {
                footnotes += checkText(chapter.get("intro"));
                passages += chapter.get("intro").get("quran").size();
            }
            for (JsonNode d : chapter.get("items")) {
                items++;
                footnotes += checkText(d.get("body"));
                passages += d.get("body").get("quran").size();
                assertThat(d.get("sunnah").get("url").asString()).startsWith("https://sunnah.com/");
            }
            assertThat(chapter.get("items")).hasSize(c.get("itemCount").asInt());
        }
        assertThat(items).isEqualTo(267);
        assertThat(footnotes).isEqualTo(314);
        assertThat(passages).isEqualTo(27);
    }

    @Test
    @DisplayName("A Quran passage comes from the Tanzil text: whole ayahs as stored, a quoted part cut at its words")
    void quranFromTanzil() throws Exception {
        // when: «فضل الذكر» — 2:152 whole, 33:35 from its 21st word, the «الم» of 2:1 after its basmala
        JsonNode quran = data("/v1/adhkar/chapters/0").get("intro").get("quran");
        // then
        assertThat(quran).hasSize(5);
        assertThat(quran.get(0).get("ayahs").get(0).get("text").asString()).isEqualTo(ayah(2, 152));
        assertThat(quran.get(0).get("ayahs").get(0).get("toEnd").asBoolean()).isTrue();
        String part = quran.get(2).get("ayahs").get(0).get("text").asString();
        assertThat(quran.get(2).get("ayahs").get(0).get("fromStart").asBoolean()).isFalse();
        assertThat(ayah(33, 35)).endsWith(part);
        String[] alm = ayah(2, 1).split(" ");
        assertThat(quran.get(4).get("ayahs").get(0).get("text").asString()).isEqualTo(alm[alm.length - 1]);

        // when: Ayat al-Kursi in the dhikr after the prayer (75), and 3:190 – 200 on waking (4)
        JsonNode kursi = dhikr(75).get("body").get("quran").get(0);
        JsonNode waking = dhikr(4).get("body").get("quran").get(0);
        // then
        assertThat(kursi.get("surah").asInt()).isEqualTo(2);
        assertThat(kursi.get("ayahs").get(0).get("text").asString()).isEqualTo(ayah(2, 255));
        assertThat(waking.get("ayahs")).hasSize(11);
        assertThat(waking.get("ayahs").get(10).get("text").asString()).isEqualTo(ayah(3, 200));

        // when: the three surahs of the morning and evening (76), whose page prints two brackets the other way
        JsonNode three = dhikr(76).get("body").get("quran");
        // then: al-Ikhlas, al-Falaq and al-Nas, each whole from Tanzil
        assertThat(three).hasSize(3);
        for (int k = 0; k < 3; k++) {
            assertThat(three.get(k).get("surah").asInt()).isEqualTo(112 + k);
            assertThat(three.get(k).get("ayahs").get(0).get("fromStart").asBoolean()).isTrue();
        }
        assertThat(three.get(2).get("ayahs")).hasSize(6);
    }

    @Test
    @DisplayName("A dhikr said in the Quran's words keeps its tashkeel: the dua of Dhu al-Nun yes, waking's first no")
    void quranWording() throws Exception {
        // when / then — 124 is 21:87's words without ﴿ ﴾; 1 holds no four Quran words in a row
        assertThat(dhikr(124).get("body").get("quranWording").asBoolean()).isTrue();
        assertThat(dhikr(128).get("body").get("quranWording").asBoolean()).isTrue();
        assertThat(dhikr(1).get("body").get("quranWording").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("A count is the book's own: «مائة مرَّةٍ» is 100; sunnah.com's page until the sync fetched it")
    void countsAndSunnah() throws Exception {
        // when
        JsonNode d = dhikr(91);
        // then
        assertThat(d.get("repeatCount").asInt()).isEqualTo(100);
        assertThat(d.get("repeatText").asString()).isEqualTo("مائة مرَّةٍ");
        assertThat(d.get("body").get("text").asString()).contains("مائة مرَّةٍ");
        assertThat(d.get("sunnah").get("url").asString())
                .isEqualTo("https://sunnah.com/hisn:" + d.get("sunnah").get("number").asString());
        assertThat(dhikr(1).get("repeatCount").isNull()).isTrue();
    }

    @Test
    @DisplayName("The 52 virtues: pieces of «فضل الذكر» each with its footnote, footnotes and adhkar by their dhikr")
    void virtues() throws Exception {
        // when
        JsonNode virtues = data("/v1/adhkar/virtues").get("virtues");
        // then
        assertThat(virtues).hasSize(52);
        JsonNode first = virtues.get(0);
        assertThat(first.get("kind").asString()).isEqualTo("FADL_AL_DHIKR");
        assertThat(first.get("body").get("text").asString()).startsWith("قَالَ اللَّهُ تَعَالَى").endsWith("⟦7:1⟧");
        assertThat(first.get("body").get("quran")).hasSize(1);
        assertThat(first.get("body").get("footnotes")).hasSize(1);
        JsonNode second = virtues.get(1);
        assertThat(second.get("body").get("text").asString()).startsWith("﴿");
        assertThat(second.get("body").get("quran").get(0).get("occurrence").asInt()).isEqualTo(1);
        assertThat(second.get("body").get("quran").get(0).get("surah").asInt()).isEqualTo(33);
        JsonNode footnote = virtues.get(31);
        assertThat(footnote.get("kind").asString()).isEqualTo("FOOTNOTE");
        assertThat(footnote.get("item").asInt()).isEqualTo(2);
        for (JsonNode v : virtues) {
            checkText(v.get("body"));
        }
    }

    @Test
    @DisplayName("An unknown part answers 404 NOT_FOUND_ADHKAR_CHAPTER")
    void unknownPart() throws Exception {
        // when / then
        mockMvc.perform(get("/v1/adhkar/chapters/133").with(AdhkarIntegrationTest::newClient))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_ADHKAR_CHAPTER"));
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
     * One dhikr, from its part's answer.
     *
     * @param number the dhikr's number
     * @return its answer
     * @throws Exception if the request fails
     */
    private JsonNode dhikr(int number) throws Exception {
        int chapter = jdbcTemplate.queryForObject("select chapter_id from hisn_item where pk_id = ?", Integer.class,
                number);
        for (JsonNode d : data("/v1/adhkar/chapters/" + chapter).get("items")) {
            if (d.get("number").asInt() == number) {
                return d;
            }
        }
        throw new AssertionError("dhikr " + number);
    }

    /**
     * An answer's {@code data}.
     *
     * @param path the endpoint
     * @return its data
     * @throws Exception if the request fails or does not answer 200
     */
    private JsonNode data(String path) throws Exception {
        String body = mockMvc.perform(get(path).with(AdhkarIntegrationTest::newClient)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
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
        request.setRemoteAddr("10.7." + n / 250 + "." + n % 250);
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
