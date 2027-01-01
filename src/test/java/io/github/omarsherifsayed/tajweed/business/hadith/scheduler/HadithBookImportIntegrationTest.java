package io.github.omarsherifsayed.tajweed.business.hadith.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.hadith.scheduler.HadithBookImport.HadithFile;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Proves the reading of a book of hadith that is not sunnah.com's (F13) with a made-up one: its introduction, a chapter without a
 * title, a text without a number, the ayah from the Tanzil text, the search, a corrected file under the same key, a changed file refused.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HadithBookImportIntegrationTest {

    /** The made-up book's code. */
    private static final String CODE = "TEST_HADITH";

    /** Its path. */
    private static final String PATH = "/v1/hadith-collections/test-hadith/books";

    /** The folder of the made-up file. */
    @TempDir
    private Path folder;

    /** The import. */
    @Autowired
    private HadithBookImport hadithBookImport;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Takes the made-up book out again: the other tests count the collections. */
    @AfterEach
    void clean() {
        hadithBookImport.remove(CODE);
    }

    @Test
    @DisplayName("A book is read whole and browsed as a collection: its edition, its sections, its texts with their chapters")
    void reads() throws Exception {
        // when
        hadithBookImport.run(folder, List.of(book("TESTONLY first", 1)));
        // then
        mockMvc.perform(get("/v1/hadith-collections")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collections[-1].name").value("test-hadith"))
                .andExpect(jsonPath("$.data.collections[-1].titleEn").isEmpty())
                .andExpect(jsonPath("$.data.collections[-1].hadithCount").value(3))
                .andExpect(jsonPath("$.data.collections[-1].edition.narrator").value("TEST NARRATOR"))
                .andExpect(jsonPath("$.data.collections[-1].edition.notice")
                        .value(org.hamcrest.Matchers.containsString("CC BY-NC-SA 4.0")));
        mockMvc.perform(get(PATH)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.books.length()").value(2))
                .andExpect(jsonPath("$.data.books[0].number").value("0"))
                .andExpect(jsonPath("$.data.books[1].nameAr").value("TEST SECTION"))
                .andExpect(jsonPath("$.data.books[1].hadithCount").value(2))
                .andExpect(jsonPath("$.data.credit.name").value("OpenITI"));
        mockMvc.perform(get(PATH + "/0/hadiths")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hadiths[0].number").isEmpty())
                .andExpect(jsonPath("$.data.hadiths[0].page").isEmpty())
                .andExpect(jsonPath("$.data.hadiths[0].texts[0].chapterTitle").isEmpty())
                .andExpect(jsonPath("$.data.hadiths[0].texts[0].quran").isEmpty());
        mockMvc.perform(get(PATH + "/7/hadiths").param("size", "1").param("page", "1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.hadiths.length()").value(1))
                .andExpect(jsonPath("$.data.hadiths[0].number").value("12 م"))
                .andExpect(jsonPath("$.data.hadiths[0].page").value(5))
                .andExpect(jsonPath("$.data.hadiths[0].sourceUrl").value("https://example.test/"))
                .andExpect(jsonPath("$.data.hadiths[0].texts[0].language").value("ar"))
                .andExpect(jsonPath("$.data.hadiths[0].texts[0].chapterTitle").value("TEST CHAPTER 2"))
                .andExpect(jsonPath("$.data.hadiths[0].texts[0].grades").isEmpty())
                .andExpect(jsonPath("$.data.hadiths[0].texts[0].body").value("TESTONLY first ﴿x﴾"))
                .andExpect(jsonPath("$.data.hadiths[0].texts[0].quran[0].surah").value(112));
        mockMvc.perform(get(PATH + "/8/hadiths")).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("select obtained_on::text from content_source where code = ?", String.class, CODE))
                .isEqualTo("2026-12-27");
    }

    @Test
    @DisplayName("A book is searched with the collections, alone, and in one of its sections; a corrected file takes its place")
    void searches() throws Exception {
        // given: the search has read the collections without it
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "نصتجريبي")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        // when
        hadithBookImport.run(folder, List.of(book("نصتجريبي", 1)));
        int id = jdbcTemplate.queryForObject("select pk_id from hadith_book where code = ?", Integer.class, CODE);
        // then
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "نَصتجريبي")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.counts[0].collection").value("test-hadith"))
                .andExpect(jsonPath("$.data.hits[0].place.book.number").value("7"))
                .andExpect(jsonPath("$.data.hits[0].hadith.texts[0].quran[0].ayahs.length()").value(1));
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "١٢").param("collection", "test-hadith")
                .param("book", "7")).andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "نصتجريبي").param("collection", "test-hadith")
                .param("book", "0")).andExpect(jsonPath("$.data.total").value(0));
        // when: a corrected file
        hadithBookImport.run(folder, List.of(book("مصححتجريبي", 1)));
        // then
        assertThat(jdbcTemplate.queryForObject("select pk_id from hadith_book where code = ?", Integer.class, CODE)).isEqualTo(id);
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "نصتجريبي")).andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/v1/hadith-collections/search").param("q", "مصححتجريبي")).andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("A file that is missing, changed, of other counts, or with a passage it does not place writes nothing")
    void refuses() throws Exception {
        // given
        HadithFile unplaced = book("TEST ﴿y﴾", 1);
        hadithBookImport.run(folder, List.of(unplaced));
        HadithFile good = book("TEST ONLY", 1);
        // when
        hadithBookImport.run(folder, List.of(
                new HadithFile(CODE, good.file(), "0".repeat(64), 2, 3, 3, 1),
                new HadithFile(CODE, "none.json", good.sha256(), 2, 3, 3, 1),
                new HadithFile(CODE, good.file(), good.sha256(), 2, 3, 4, 1),
                book("TEST ONLY", 2)));
        // then
        mockMvc.perform(get(PATH)).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("select count(*) from content_source where code = ?", Integer.class, CODE)).isZero();
    }

    /**
     * Writes a made-up book: an introduction of one text, and a section of two chapters with a text each.
     *
     * @param text  the last text, before its ayah
     * @param first the first text's place in its chapter; right when 1
     * @return what is asked of it
     * @throws Exception if the file cannot be written
     */
    private HadithFile book(String text, int first) throws Exception {
        byte[] bytes = """
                {"code": "TEST_HADITH", "title": "TEST TITLE", "author": "TEST AUTHOR", "narrator": "TEST NARRATOR",
                 "edition": "TEST EDITION", "source": "https://example.test/", "obtainedOn": "2026-12-27", "corrections": [],
                 "books": [{"position": 1, "number": null, "title": "TEST INTRODUCTION", "page": null},
                           {"position": 2, "number": 7, "title": "TEST SECTION", "page": 4}],
                 "chapters": [{"position": 1, "book": 1, "title": null, "page": null},
                              {"position": 2, "book": 2, "title": "TEST CHAPTER 1", "page": 4},
                              {"position": 3, "book": 2, "title": "TEST CHAPTER 2", "page": 5}],
                 "items": [{"chapter": 1, "position": %d, "number": null, "page": null, "text": "TEST ONLY"},
                           {"chapter": 2, "position": 1, "number": "1", "page": 4, "text": "TEST ONLY"},
                           {"chapter": 3, "position": 1, "number": "12 م", "page": 5, "text": "%s ﴿x﴾"}],
                 "quran": [{"chapter": 3, "item": 1, "occurrence": 1, "surah": 112, "ayahFrom": 1, "ayahTo": 1,
                            "wordFrom": null, "wordTo": null}]}
                """.formatted(first, text).getBytes(StandardCharsets.UTF_8);
        String name = "book-" + ContentFiles.sha256(bytes) + ".json";
        Files.write(folder.resolve(name), bytes);
        return new HadithFile(CODE, name, ContentFiles.sha256(bytes), 2, 3, 3, 1);
    }
}
