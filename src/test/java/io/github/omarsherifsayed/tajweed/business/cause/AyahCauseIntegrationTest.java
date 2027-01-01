package io.github.omarsherifsayed.tajweed.business.cause;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.book.repository.BookRepository;
import io.github.omarsherifsayed.tajweed.business.cause.schema.response.DtoCauseBook;
import io.github.omarsherifsayed.tajweed.business.cause.service.impl.AyahCauseRetrievalServiceImpl;
import io.github.omarsherifsayed.tajweed.business.quran.repository.AyahRepository;
import io.github.omarsherifsayed.tajweed.business.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.text.repository.BookPartRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Proves, with a book written for this test, that an ayah is answered with the texts the list places at it and no other, and that a
 * book in another state than the list's is left out; and that the application's own list names ayahs that exist.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AyahCauseIntegrationTest {

    /** The checksum the made-up book is stored with. */
    private static final String STORED = "1".repeat(64);

    /** Reads the ayahs. */
    @Autowired
    private AyahRepository ayahs;

    /** Reads the books. */
    @Autowired
    private BookRepository books;

    /** Reads the Quran passages. */
    @Autowired
    private BookPartRepository parts;

    /** Joins a text with its passages. */
    @Autowired
    private BookTexts texts;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbc;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** Writes the made-up book: one chapter of four texts, the second with a passage. */
    @BeforeEach
    void write() {
        clean();
        jdbc.update("insert into book (pk_id, code, kind, title, author, edition, source_url, sha256) values (9100, 'TEST_CAUSES', "
                + "'KNOWLEDGE', 'TEST CAUSES', 'TEST AUTHOR', 'TEST ONLY', 'https://example.test/', ?)", STORED);
        jdbc.update("insert into book_chapter (book_id, position, title, page) values (9100, 3, 'TEST SURAH', 1)");
        jdbc.update("insert into book_item (chapter_id, position, text) select pk_id, n, 'TEST ONLY ' || n || ' ﴿x﴾' "
                + "from book_chapter, generate_series(1, 4) n where book_id = 9100");
        jdbc.update("insert into book_quran_passage (item_id, occurrence, surah_id, ayah_from, ayah_to) select i.pk_id, 1, 112, 1, 1 "
                + "from book_item i join book_chapter c on c.pk_id = i.chapter_id where c.book_id = 9100 and i.position = 2");
    }

    /** Takes it out again: the other tests read the same database. */
    @AfterEach
    void clean() {
        String items = "(select i.pk_id from book_item i join book_chapter c on c.pk_id = i.chapter_id where c.book_id = 9100)";
        jdbc.update("delete from book_quran_passage where item_id in " + items);
        jdbc.update("delete from book_item where pk_id in " + items);
        jdbc.update("delete from book_chapter where book_id = 9100");
        jdbc.update("delete from book where pk_id = 9100");
    }

    @Test
    @DisplayName("An ayah is answered with the texts placed at it, in order, each with its passages; another ayah with none")
    void placed() {
        // given
        AyahCauseRetrievalServiceImpl service = service(STORED);
        // when
        List<DtoCauseBook> found = service.getAyahCauses(112, 1).books();
        // then
        assertThat(found).singleElement().satisfies(b -> {
            assertThat(b.source().code()).isEqualTo("TEST_CAUSES");
            assertThat(b.chapter()).isEqualTo(3);
            assertThat(b.chapterTitle()).isEqualTo("TEST SURAH");
            assertThat(b.texts()).extracting(t -> t.text()).containsExactly("TEST ONLY 1 ﴿x﴾", "TEST ONLY 2 ﴿x﴾", "TEST ONLY 4 ﴿x﴾");
            assertThat(b.texts().get(0).quran()).isEmpty();
            assertThat(b.texts().get(1).quran()).singleElement().satisfies(q -> assertThat(q.surah()).isEqualTo(112));
        });
        assertThat(service.getAyahCauses(112, 2).books()).isEmpty();
    }

    @Test
    @DisplayName("A book stored from another file than the list's is left out")
    void otherState() {
        assertThat(service("2".repeat(64)).getAyahCauses(112, 1).books()).isEmpty();
    }

    @Test
    @DisplayName("The API answers an ayah without its private books with an empty list, asked about each time, and an unknown ayah with 404")
    void api() throws Exception {
        mockMvc.perform(get("/v1/surahs/2/ayahs/6/causes"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache, public"))
                .andExpect(jsonPath("$.data.books").isEmpty());
        mockMvc.perform(get("/v1/surahs/112/ayahs/5/causes")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Every ayah the application's list names is in the Quran, and each has at least one text")
    void list() {
        Map<Integer, Integer> counts = new HashMap<>();
        jdbc.query("select surah_id, count(*) from ayah group by surah_id", rs -> {
            counts.put(rs.getInt(1), rs.getInt(2));
        });
        assertThat(RevelationCauses.read().books()).isNotEmpty().allSatisfy(b -> assertThat(b.ayahs().keySet()).isNotEmpty().allSatisfy(a -> {
            String[] place = a.split(":");
            assertThat(Integer.parseInt(place[1])).isBetween(1, counts.get(Integer.parseInt(place[0])));
            assertThat(b.place(Integer.parseInt(place[0]), Integer.parseInt(place[1])).items()).isNotEmpty().isSorted().doesNotHaveDuplicates();
        }));
    }

    /**
     * The service with a list written for this test.
     *
     * @param sha256 the checksum the list was made from
     * @return the service
     */
    private AyahCauseRetrievalServiceImpl service(String sha256) {
        return new AyahCauseRetrievalServiceImpl(new RevelationCauses(List.of(
                new RevelationCauses.Book("TEST_CAUSES", sha256, Map.of("112:1", "3:1-2,4")))), ayahs, books, parts, texts);
    }
}
