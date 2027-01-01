package io.github.omarsherifsayed.tajweed.business.book.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.book.content.BookContent.Book;
import io.github.omarsherifsayed.tajweed.business.book.scheduler.PrivateBookImport.PrivateBook;
import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Proves the reading of a private book (F39, F12) with made-up ones; of the Names: a page its text does not name, the 1st Name, the
 * ayah from the Tanzil text, a corrected file in place of the earlier one, a changed or missing file refused; of the adhkar:
 * the parts, a number that goes on in the next chapter and one printed twice, the search beside «حصن المسلم».
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PrivateBookImportIntegrationTest {

    /** The made-up book's code. */
    private static final String CODE = "TEST_NAMES";

    /** The code of a made-up book read after it. */
    private static final String LATER = "TEST_LATER";

    /** The folder of the made-up file. */
    @TempDir
    private Path folder;

    /** The import. */
    @Autowired
    private PrivateBookImport privateBookImport;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Takes the made-up books out again: the other tests count the books. */
    @AfterEach
    void clean() {
        privateBookImport.remove(CODE);
        privateBookImport.remove(LATER);
    }

    @Test
    @DisplayName("A client that keeps the list of books is told at once when one is added, and a 304 while none is")
    void listAskedAbout() throws Exception {
        // given
        String kept = mockMvc.perform(get("/v1/books")).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache, public"))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mockMvc.perform(get("/v1/books").header(HttpHeaders.IF_NONE_MATCH, kept)).andExpect(status().isNotModified());
        // when
        privateBookImport.run(folder, List.of(book(CODE, "TEST ONLY first")));
        // then
        mockMvc.perform(get("/v1/books").header(HttpHeaders.IF_NONE_MATCH, kept)).andExpect(status().isOk());
        mockMvc.perform(get("/v1/adhkar/search").param("q", "TESTONLY"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache, public"));
    }

    @Test
    @DisplayName("A book is read whole, served with its licence and without a page it does not name, and replaced when corrected")
    void reads() throws Exception {
        // when
        privateBookImport.run(folder, List.of(book(CODE, "TEST ONLY first")));
        // then
        mockMvc.perform(get("/v1/books/" + CODE + "/chapters/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").isEmpty())
                .andExpect(jsonPath("$.data.source.kind").value("NAMES"))
                .andExpect(jsonPath("$.data.source.notice").value(org.hamcrest.Matchers.containsString("CC BY-NC-SA 4.0")))
                .andExpect(jsonPath("$.data.items[0].page").isEmpty())
                .andExpect(jsonPath("$.data.items[0].body.text").value("TEST ONLY first ﴿x﴾"))
                .andExpect(jsonPath("$.data.items[0].body.quran[0].surah").value(112));
        assertThat(names()).containsExactly("TEST ONLY");
        // when: the same file again, then a corrected one
        int id = jdbcTemplate.queryForObject("select pk_id from book_chapter where title = 'TEST ONLY'", Integer.class);
        privateBookImport.run(folder, List.of(book(CODE, "TEST ONLY first")));
        assertThat(jdbcTemplate.queryForObject("select pk_id from book_chapter where title = 'TEST ONLY'", Integer.class))
                .isEqualTo(id);
        privateBookImport.run(folder, List.of(book(LATER, "TEST ONLY later")));
        privateBookImport.run(folder, List.of(book(CODE, "TEST ONLY second")));
        // then: the corrected book is still before the one read after it
        assertThat(jdbcTemplate.queryForList("select code from book where code like 'TEST%' order by pk_id", String.class))
                .containsExactly(CODE, LATER);
        mockMvc.perform(get("/v1/books/" + CODE + "/chapters/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].body.text").value("TEST ONLY second ﴿x﴾"));
        assertThat(names()).containsExactly("TEST ONLY");
    }

    @Test
    @DisplayName("A book that left the application is taken out at the start")
    void takesOut() throws Exception {
        // given: a made-up book in the place of one that left
        byte[] bytes = """
                {"code": "DAW_LAMI", "kind": "KNOWLEDGE", "title": "TEST ONLY", "author": "TEST ONLY", "edition": "TEST ONLY",
                 "source": "https://example.test/", "obtainedOn": "2026-12-30", "footnotes": [], "names": [], "quran": [],
                 "chapters": [{"position": 1, "part": null, "title": "TEST ONLY", "page": 1, "text": null}],
                 "items": [{"chapter": 1, "position": 1, "number": null, "text": "TEST ONLY", "repeatCount": null,
                            "repeatText": null, "page": 1}]}
                """.getBytes(StandardCharsets.UTF_8);
        Files.write(folder.resolve("gone.json"), bytes);
        privateBookImport.run(folder, List.of(new PrivateBook("DAW_LAMI",
                new Book("gone.json", ContentFiles.sha256(bytes), 1, 1, 0, 0, 0), 0)));
        mockMvc.perform(get("/v1/books/DAW_LAMI/chapters/1")).andExpect(status().isOk());
        // when
        privateBookImport.onReady();
        // then
        mockMvc.perform(get("/v1/books/DAW_LAMI/chapters/1")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("An unnumbered treatise keeps its paragraphs in order and is searchable alone and with all adhkar")
    void unnumberedAdhkar() throws Exception {
        // given
        byte[] bytes = """
                {"code": "TEST_NAMES", "kind": "ADHKAR", "title": "TEST ONLY", "author": "TEST ONLY", "edition": "TEST ONLY",
                 "source": "https://example.test/", "obtainedOn": "2026-12-28", "footnotes": [], "names": [],
                 "chapters": [{"position": 1, "part": "TEST ONLY", "title": "TEST ONLY", "page": 5, "text": null}],
                 "items": [{"chapter": 1, "position": 1, "number": null, "text": "TEST ONLY first", "repeatCount": null,
                            "repeatText": null, "page": null},
                           {"chapter": 1, "position": 2, "number": null, "text": "TEST ONLY unnumbered", "repeatCount": null,
                            "repeatText": null, "page": null}],
                 "quran": []}
                """.getBytes(StandardCharsets.UTF_8);
        Files.write(folder.resolve("treatise.json"), bytes);
        // when
        privateBookImport.run(folder, List.of(new PrivateBook(CODE,
                new Book("treatise.json", ContentFiles.sha256(bytes), 1, 2, 0, 0, 0), 0)));
        // then
        mockMvc.perform(get("/v1/books/" + CODE + "/chapters/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].number").isEmpty())
                .andExpect(jsonPath("$.data.items[1].body.text").value("TEST ONLY unnumbered"));
        mockMvc.perform(get("/v1/adhkar/search").param("q", "unnumbered").param("book", CODE))
                .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get("/v1/adhkar/search").param("q", "unnumbered"))
                .andExpect(jsonPath("$.data.counts[0].book").value(CODE));
    }

    @Test
    @DisplayName("A book of adhkar has its parts and its numbers through the chapters, from the first one printed, one text under two of them and one without its own, and is searched beside Hisn al-Muslim")
    void adhkar() throws Exception {
        // given: the search has read the books without it
        mockMvc.perform(get("/v1/adhkar/search").param("q", "TESTONLY")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0)).andExpect(jsonPath("$.data.counts").isEmpty());
        byte[] bytes = """
                {"code": "TEST_NAMES", "kind": "ADHKAR", "title": "TEST ONLY", "author": "TEST ONLY", "edition": "TEST ONLY",
                 "source": "https://example.test/", "obtainedOn": "2026-12-27", "footnotes": [], "names": [],
                 "chapters": [{"position": 1, "part": null, "title": "TEST ONLY 1", "page": 3, "text": null},
                              {"position": 2, "part": "TEST PART", "title": "TEST ONLY 2", "page": 4, "text": null}],
                 "items": [{"chapter": 1, "position": 1, "number": 40, "numberTo": 41, "text": "TESTONLY one", "repeatCount": null,
                            "repeatText": null, "page": 3},
                           {"chapter": 2, "position": 1, "number": 42, "text": "TESTONLY two ﴿x﴾", "repeatCount": null,
                            "repeatText": null, "page": 4},
                           {"chapter": 2, "position": 2, "number": 42, "text": "one TESTONLY", "repeatCount": null,
                            "repeatText": null, "page": 4},
                           {"chapter": 2, "position": 3, "number": null, "numberTo": 43, "text": "TEST ONLY, its number not agreed on",
                            "repeatCount": null, "repeatText": null, "page": 4},
                           {"chapter": 2, "position": 4, "number": 44, "text": "TEST ONLY last", "repeatCount": null,
                            "repeatText": null, "page": 4}],
                 "quran": [{"chapter": 2, "item": 1, "occurrence": 1, "surah": 112, "ayahFrom": 1, "ayahTo": 1,
                            "wordFrom": null, "wordTo": null}]}
                """.getBytes(StandardCharsets.UTF_8);
        Files.write(folder.resolve("adhkar.json"), bytes);
        // when
        privateBookImport.run(folder, List.of(new PrivateBook(CODE,
                new Book("adhkar.json", ContentFiles.sha256(bytes), 2, 5, 0, 1, 0), 0)));
        // then
        mockMvc.perform(get("/v1/books/" + CODE + "/chapters/1")).andExpect(jsonPath("$.data.part").isEmpty());
        mockMvc.perform(get("/v1/books/" + CODE + "/chapters/2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.part").value("TEST PART"))
                .andExpect(jsonPath("$.data.items[2].number").isEmpty())
                .andExpect(jsonPath("$.data.items[3].number").value(44))
                .andExpect(jsonPath("$.data.source.kind").value("ADHKAR"));
        mockMvc.perform(get("/v1/books")).andExpect(jsonPath("$.data.books[3].chapters[1].part").value("TEST PART"));
        assertThat(jdbcTemplate.queryForObject("select obtained_on::text from content_source where code = ?", String.class, CODE))
                .isEqualTo("2026-12-27");
        mockMvc.perform(get("/v1/adhkar/search").param("q", "testonly one").param("book", CODE)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.counts[0].book").value(CODE))
                .andExpect(jsonPath("$.data.hits[0].body.text").value("TESTONLY one"))
                .andExpect(jsonPath("$.data.hits[0].number").value(40))
                .andExpect(jsonPath("$.data.hits[1].chapterTitle").value("TEST ONLY 2"))
                .andExpect(jsonPath("$.data.hits[1].number").value(42));
        mockMvc.perform(get("/v1/adhkar/search").param("q", "two")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hits[0].body.quran[0].surah").value(112));
        mockMvc.perform(get("/v1/adhkar/search").param("q", "testonly").param("book", "HISN_ALMUSLIM"))
                .andExpect(jsonPath("$.data.total").value(0)).andExpect(jsonPath("$.data.counts[0].count").value(3));
    }

    @Test
    @DisplayName("A book of virtues is searched among its own kind, in its items and in a chapter's own text, not in its headings")
    void virtues() throws Exception {
        // given
        byte[] bytes = """
                {"code": "TEST_NAMES", "kind": "VIRTUES", "title": "TEST ONLY", "author": "TEST ONLY", "edition": "TEST ONLY",
                 "source": "https://example.test/", "obtainedOn": "2026-12-27", "footnotes": [], "names": [],
                 "chapters": [{"position": 1, "title": "TEST ONLY 1", "page": 3, "text": "TESTONLY own ﴿x﴾"}],
                 "items": [{"chapter": 1, "position": 1, "number": null, "text": "§ TESTONLY heading", "repeatCount": null,
                            "repeatText": null, "page": 3},
                           {"chapter": 1, "position": 2, "number": null, "text": "TESTONLY item", "repeatCount": null,
                            "repeatText": null, "page": 4}],
                 "quran": [{"chapter": 1, "item": null, "occurrence": 1, "surah": 112, "ayahFrom": 1, "ayahTo": 1,
                            "wordFrom": null, "wordTo": null}]}
                """.getBytes(StandardCharsets.UTF_8);
        Files.write(folder.resolve("virtues.json"), bytes);
        // when
        privateBookImport.run(folder, List.of(new PrivateBook(CODE,
                new Book("virtues.json", ContentFiles.sha256(bytes), 1, 2, 0, 1, 0), 0)));
        // then
        mockMvc.perform(get("/v1/books/search").param("q", "testonly").param("kind", "VIRTUES")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.counts[0].book").value(CODE))
                .andExpect(jsonPath("$.data.hits[0].body.text").value("TESTONLY own ﴿x﴾"))
                .andExpect(jsonPath("$.data.hits[0].body.quran[0].surah").value(112))
                .andExpect(jsonPath("$.data.hits[1].page").value(4));
        mockMvc.perform(get("/v1/books/search").param("q", "testonly").param("kind", "RUQYAH"))
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/v1/adhkar/search").param("q", "testonly")).andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/v1/books/search").param("q", "testonly").param("kind", "NONE")).andExpect(status().isBadRequest());
        // Without a kind, every book is searched.
        mockMvc.perform(get("/v1/books/search").param("q", "testonly")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2)).andExpect(jsonPath("$.data.counts[0].book").value(CODE));
    }

    @Test
    @DisplayName("A file that is missing, changed or has too few Names writes nothing")
    void refuses() throws Exception {
        // given
        PrivateBook good = book(CODE, "TEST ONLY");
        Book b = good.book();
        PrivateBook changed = new PrivateBook(CODE, new Book(b.file(), "0".repeat(64), 1, 1, 0, 1, 0), 1);
        PrivateBook missing = new PrivateBook(CODE, new Book("none.json", b.sha256(), 1, 1, 0, 1, 0), 1);
        PrivateBook fewer = new PrivateBook(CODE, b, 2);
        // when
        privateBookImport.run(folder, List.of(changed, missing, fewer));
        // then
        assertThat(names()).isEmpty();
        mockMvc.perform(get("/v1/books/" + CODE + "/chapters/1")).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("select count(*) from content_source where code = ?", Integer.class, CODE))
                .isZero();
    }

    @Test
    @DisplayName("A book of the religion with a passage hidden in it is refused")
    void refusesHidden() throws Exception {
        // when
        privateBookImport.run(folder, List.of(book(CODE, "TEST ONLY [غير ظاهر لتعارضه مع سياسات الموقع]")));
        // then
        mockMvc.perform(get("/v1/books/" + CODE + "/chapters/1")).andExpect(status().isNotFound());
    }

    /**
     * Writes a made-up book of one Name.
     *
     * @param code its code
     * @param text the text of its only item
     * @return what is asked of it
     * @throws Exception if the file cannot be written
     */
    private PrivateBook book(String code, String text) throws Exception {
        byte[] bytes = """
                {"code": "%s", "kind": "NAMES", "title": "TEST ONLY", "author": "TEST ONLY", "edition": "TEST ONLY",
                 "source": "https://example.test/", "footnotes": [],
                 "chapters": [{"position": 1, "title": "TEST ONLY", "page": null, "text": null}],
                 "items": [{"chapter": 1, "position": 1, "number": null, "text": "%s ﴿x﴾", "repeatCount": null,
                            "repeatText": null, "page": null}],
                 "quran": [{"chapter": 1, "item": 1, "occurrence": 1, "surah": 112, "ayahFrom": 1, "ayahTo": 1,
                            "wordFrom": 5, "wordTo": null}],
                 "names": [{"number": 1, "name": "TEST ONLY", "chapter": 1}]}
                """.formatted(code, text).getBytes(StandardCharsets.UTF_8);
        Files.write(folder.resolve("test.json"), bytes);
        return new PrivateBook(code, new Book("test.json", ContentFiles.sha256(bytes), 1, 1, 0, 1, 0), 1);
    }

    /**
     * The Names stored of the made-up book.
     *
     * @return their texts
     */
    private List<String> names() {
        return jdbcTemplate.queryForList("select a.name from book_name_of_allah a join book b on b.pk_id = a.book_id "
                + "where b.code = ? order by a.number", String.class, CODE);
    }
}
