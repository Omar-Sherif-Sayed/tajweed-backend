package io.github.omarsherifsayed.tajweed.business.dua.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import db.migration.support.ContentFiles;
import db.migration.support.DuaBooks.Book;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.dua.scheduler.NameBookImport.NameBook;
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
 * Proves the reading of a private book of the Names (F39) with a made-up one: a page its text does not name, the 1st Name, the
 * ayah from the Tanzil text, a corrected file in place of the earlier one, a changed or missing file refused.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class NameBookImportIntegrationTest {

    /** The made-up book's code. */
    private static final String CODE = "TEST_NAMES";

    /** The folder of the made-up file. */
    @TempDir
    private Path folder;

    /** The import. */
    @Autowired
    private NameBookImport nameBookImport;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Takes the made-up book out again: the other tests count the books. */
    @AfterEach
    void clean() {
        nameBookImport.remove(CODE);
    }

    @Test
    @DisplayName("A book is read whole, served with its licence and without a page it does not name, and replaced when corrected")
    void reads() throws Exception {
        // when
        nameBookImport.run(folder, List.of(book("TEST ONLY first")));
        // then
        mockMvc.perform(get("/v1/duas/books/" + CODE + "/chapters/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").isEmpty())
                .andExpect(jsonPath("$.data.source.kind").value("NAMES"))
                .andExpect(jsonPath("$.data.source.notice").value(org.hamcrest.Matchers.containsString("CC BY-NC-SA 4.0")))
                .andExpect(jsonPath("$.data.items[0].page").isEmpty())
                .andExpect(jsonPath("$.data.items[0].body.text").value("TEST ONLY first ﴿x﴾"))
                .andExpect(jsonPath("$.data.items[0].body.quran[0].surah").value(112));
        assertThat(names()).containsExactly("TEST ONLY");
        // when: the same file again, then a corrected one
        int id = jdbcTemplate.queryForObject("select pk_id from dua_chapter where title = 'TEST ONLY'", Integer.class);
        nameBookImport.run(folder, List.of(book("TEST ONLY first")));
        assertThat(jdbcTemplate.queryForObject("select pk_id from dua_chapter where title = 'TEST ONLY'", Integer.class))
                .isEqualTo(id);
        nameBookImport.run(folder, List.of(book("TEST ONLY second")));
        // then
        mockMvc.perform(get("/v1/duas/books/" + CODE + "/chapters/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].body.text").value("TEST ONLY second ﴿x﴾"));
        assertThat(names()).containsExactly("TEST ONLY");
    }

    @Test
    @DisplayName("A file that is missing, changed or has too few Names writes nothing")
    void refuses() throws Exception {
        // given
        NameBook good = book("TEST ONLY");
        Book b = good.book();
        NameBook changed = new NameBook(CODE, new Book(b.file(), "0".repeat(64), 1, 1, 0, 1, 0), 1);
        NameBook missing = new NameBook(CODE, new Book("none.json", b.sha256(), 1, 1, 0, 1, 0), 1);
        NameBook fewer = new NameBook(CODE, b, 2);
        // when
        nameBookImport.run(folder, List.of(changed, missing, fewer));
        // then
        assertThat(names()).isEmpty();
        mockMvc.perform(get("/v1/duas/books/" + CODE + "/chapters/1")).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("select count(*) from content_source where code = ?", Integer.class, CODE))
                .isZero();
    }

    /**
     * Writes a made-up book of one Name.
     *
     * @param text the text of its only item
     * @return what is asked of it
     * @throws Exception if the file cannot be written
     */
    private NameBook book(String text) throws Exception {
        byte[] bytes = """
                {"code": "TEST_NAMES", "kind": "NAMES", "title": "TEST ONLY", "author": "TEST ONLY", "edition": "TEST ONLY",
                 "source": "https://example.test/", "footnotes": [],
                 "chapters": [{"position": 1, "title": "TEST ONLY", "page": null, "text": null}],
                 "items": [{"chapter": 1, "position": 1, "number": null, "text": "%s ﴿x﴾", "repeatCount": null,
                            "repeatText": null, "page": null}],
                 "quran": [{"chapter": 1, "item": 1, "occurrence": 1, "surah": 112, "ayahFrom": 1, "ayahTo": 1,
                            "wordFrom": 5, "wordTo": null}],
                 "names": [{"number": 1, "name": "TEST ONLY", "chapter": 1}]}
                """.formatted(text).getBytes(StandardCharsets.UTF_8);
        Files.write(folder.resolve("test.json"), bytes);
        return new NameBook(CODE, new Book("test.json", ContentFiles.sha256(bytes), 1, 1, 0, 1, 0), 1);
    }

    /**
     * The Names stored of the made-up book.
     *
     * @return their texts
     */
    private List<String> names() {
        return jdbcTemplate.queryForList("select a.name from dua_name a join dua_book b on b.pk_id = a.book_id "
                + "where b.code = ? order by a.number", String.class, CODE);
    }
}
