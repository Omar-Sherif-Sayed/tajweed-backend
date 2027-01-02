package io.github.omarsherifsayed.tajweed.business.dictionary;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.dictionary.search.TermManifest;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.test.web.servlet.MockMvc;

/**
 * Proves the encyclopedia of terms on rows written for this test only («TEST ONLY», from no book): the titles of one term come
 * together whatever their marks, article or joined «و»; what is left out is nowhere; and what the endpoints answer.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TermIntegrationTest {

    /** An entry that the encyclopedia leaves out, by its number in the first book. */
    private static final int HIDDEN = TermManifest.read().hidden().get("tarifat").getFirst();

    /** The database. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** Three books: two that name the terms, and one that joins them; the later scholar is written first. */
    @BeforeEach
    void books() {
        empty();
        book("tawqif", 1, 1031);
        book("tarifat", 2, 816);
        book("talaba", 3, 537);
        entry("tarifat", 2_900_001, "الشُّفْعَة", "TEST ONLY tarifat 1");
        entry("tarifat", 2_900_002, "اسم الفاعل", "TEST ONLY tarifat 2");
        entry("tarifat", 2_900_003, "الشفعة", "TEST ONLY tarifat 3");
        entry("tarifat", HIDDEN, "المستور", "TEST ONLY hidden");
        entry("tawqif", 2_900_001, "والشفعه", "TEST ONLY tawqif 1");
        entry("talaba", 1, "الشُّفْعَةُ", "TEST ONLY talaba 1");
        entry("talaba", 2, "وَالْوَسْقُ", "TEST ONLY talaba 2");
        entry("talaba", 3, "ارْمُسُونِي", "TEST ONLY talaba 3");
        jdbcTemplate.update("insert into content_sync (code, status, last_started_at, last_success_at) values ('DICTIONARIES', 'OK', now(), now())");
    }

    /** Leaves no rows to the other tests. */
    @AfterEach
    void empty() {
        jdbcTemplate.update("delete from dictionary");
        jdbcTemplate.update("delete from content_sync where code = 'DICTIONARIES'");
    }

    @Test
    @DisplayName("The terms are listed by letter and by what is typed, those in most books first; what is left out is nowhere")
    void lists() throws Exception {
        mockMvc.perform(get("/v1/terms"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=3600, public"))
                .andExpect(jsonPath("$.data.all").value(3))
                .andExpect(jsonPath("$.data.terms[*].name", contains("الشفعة", "اسم الفاعل", "الوسق")))
                .andExpect(jsonPath("$.data.terms[0].dictionaries", contains("talaba", "tarifat", "tawqif")))
                .andExpect(jsonPath("$.data.dictionaries[*].code", contains("talaba", "tarifat", "tawqif")))
                .andExpect(jsonPath("$.data.letters[*].letter", contains("ا", "ش", "و")));
        mockMvc.perform(get("/v1/terms").param("letter", "ش")).andExpect(jsonPath("$.data.terms[*].slug", contains("شفعه")));
        mockMvc.perform(get("/v1/terms").param("q", "فاعل")).andExpect(jsonPath("$.data.terms[*].slug", contains("اسم-فاعل")));
        mockMvc.perform(get("/v1/terms").param("q", "المستور")).andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/v1/terms").param("q", "x")).andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/v1/terms").param("letter", "x")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A term has every entry under its letters, whole, the books by the year their author died")
    void reads() throws Exception {
        mockMvc.perform(get("/v1/terms/شفعه"))
                .andExpect(jsonPath("$.data.name").value("الشفعة"))
                .andExpect(jsonPath("$.data.books[*].dictionary.code", contains("talaba", "tarifat", "tawqif")))
                .andExpect(jsonPath("$.data.books[1].entries[*].text", contains("TEST ONLY tarifat 1", "TEST ONLY tarifat 3")))
                .andExpect(jsonPath("$.data.books[0].entries[0].head").value("الشُّفْعَةُ"))
                .andExpect(jsonPath("$.data.previous.slug").value("اسم-فاعل"))
                .andExpect(jsonPath("$.data.next.slug").value("وسق"));
        mockMvc.perform(get("/v1/terms/الشفعة")).andExpect(jsonPath("$.data.slug").value("شفعه"));
        mockMvc.perform(get("/v1/terms/اسم-فاعل")).andExpect(jsonPath("$.data.previous").value(nullValue()));
        mockMvc.perform(get("/v1/terms/مستور")).andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/terms/x")).andExpect(status().isNotFound());
    }

    /**
     * Writes a book.
     *
     * @param code     its code
     * @param position its place among the books
     * @param died     the year its author died
     */
    private void book(String code, int position, int died) {
        jdbcTemplate.update("insert into dictionary (code, category, title, author, death_year_hijri, source_url, entry_count, position) "
                + "values (?, 'TERMS', ?, 'TEST ONLY', ?, 'https://example.org', 1, ?)", code, code, died, position);
    }

    /**
     * Writes an entry at the end of its book.
     *
     * @param book   the book's code
     * @param number its number
     * @param head   its title
     * @param text   its text
     */
    private void entry(String book, int number, String head, String text) {
        jdbcTemplate.update("insert into dictionary_entry (dictionary_id, source_number, position, head, text, volume, chapter, is_section, "
                + "root_inferred, search_vector) select d.pk_id, ?, 1 + (select count(*) from dictionary_entry e where e.dictionary_id = d.pk_id), "
                + "?, ?, 1, 'TEST ONLY', false, false, '' from dictionary d where d.code = ?", number, head, text, book);
    }
}
