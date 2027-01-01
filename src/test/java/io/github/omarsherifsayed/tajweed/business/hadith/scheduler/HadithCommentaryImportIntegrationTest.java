package io.github.omarsherifsayed.tajweed.business.hadith.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.hadith.scheduler.HadithCommentaryImport.CommentaryFile;
import io.github.omarsherifsayed.tajweed.business.hadith.search.HadithExplanationIndex;
import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
 * Proves the explanations of the hadiths (F13) with a made-up collection, commentary and explanation: a passage on a hadith before
 * the one on its chapter, HadeethEnc's joined by the words, a hadith taken out and come again, a changed file refused.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HadithCommentaryImportIntegrationTest {

    /** The made-up commentary's code. */
    private static final String CODE = "TEST_COMMENTARY";

    /** The path of the made-up hadiths. */
    private static final String HADITHS = "/v1/hadith-collections/test-explained/books/1/hadiths";

    /** The path of the explanations. */
    private static final String EXPLANATIONS = "/v1/hadith-collections/explanations/";

    /** Made-up words that are no hadith. */
    private static final String WORDS = "TESTONLY alpha beta gamma delta epsilon zeta eta theta";

    /** The folder of the made-up file. */
    @TempDir
    private Path folder;

    /** The import. */
    @Autowired
    private HadithCommentaryImport commentaryImport;

    /** Which hadiths HadeethEnc explains. */
    @Autowired
    private HadithExplanationIndex index;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbc;

    /** Writes a collection of one book with three hadiths, and an explained hadith of HadeethEnc with the words of the first. */
    @BeforeEach
    void write() {
        jdbc.update("insert into sunnah_collection (pk_id, name, position, has_books, has_chapters, fetched_at) "
                + "values (9001, 'test-explained', 99, true, false, now())");
        jdbc.update("insert into sunnah_book (pk_id, collection_id, book_number, position, fetched_at) values (9001, 9001, '1', 1, now())");
        for (int i = 1; i <= 3; i++) {
            hadith(i);
        }
        jdbc.update("insert into hadeethenc_hadith (pk_id, listed_at) values (9001, now())");
        for (String language : List.of("ar", "en")) {
            jdbc.update("insert into hadeethenc_hadith_text (hadith_id, language, title, hadeeth, grade, explanation, sha256, fetched_at) "
                    + "values (9001, ?, 'TEST', ?, 'TEST', ?, 'x', now())", language, WORDS, "TEST SHORT " + language);
        }
        index.forget();
    }

    /** Takes them out again: the other tests count the collections. */
    @AfterEach
    void clean() {
        commentaryImport.remove(CODE);
        jdbc.update("delete from sunnah_collection where pk_id = 9001");
        jdbc.update("delete from hadeethenc_hadith where pk_id = 9001");
        index.forget();
    }

    @Test
    @DisplayName("A hadith gives a key when a book explains it, and the key gives each book apart: on the hadith, then on its chapter")
    void explains() throws Exception {
        // when
        commentaryImport.run(folder, List.of(file("TEST ON TWO", 5)));
        // then
        mockMvc.perform(get(HADITHS)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hadiths[0].explained").value(9001))
                .andExpect(jsonPath("$.data.hadiths[1].explained").value(9002))
                .andExpect(jsonPath("$.data.hadiths[2].explained").isEmpty());
        mockMvc.perform(get("/v1/hadith-collections")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentaries.length()").value(1))
                .andExpect(jsonPath("$.data.commentaries[0].title").value("TEST TITLE"))
                .andExpect(jsonPath("$.data.commentaries[0].collection").value("test-explained"))
                .andExpect(jsonPath("$.data.commentaries[0].hadiths").value(2));
        mockMvc.perform(get(EXPLANATIONS + 9001).header("Accept-Language", "en")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.explanations.length()").value(2))
                .andExpect(jsonPath("$.data.explanations[0].code").value("HADEETHENC"))
                .andExpect(jsonPath("$.data.explanations[0].language").value("en"))
                .andExpect(jsonPath("$.data.explanations[0].sourceUrl").value("https://hadeethenc.com/en/browse/hadith/9001"))
                .andExpect(jsonPath("$.data.explanations[0].passages[0].text").value("TEST SHORT en"))
                .andExpect(jsonPath("$.data.explanations[1].code").value(CODE))
                .andExpect(jsonPath("$.data.explanations[1].authorDied").value(700))
                .andExpect(jsonPath("$.data.explanations[1].language").value("ar"))
                .andExpect(jsonPath("$.data.explanations[1].passages.length()").value(2))
                .andExpect(jsonPath("$.data.explanations[1].passages[0].number").value(1))
                .andExpect(jsonPath("$.data.explanations[1].passages[0].page").value(4))
                .andExpect(jsonPath("$.data.explanations[1].passages[1].number").isEmpty())
                .andExpect(jsonPath("$.data.explanations[1].passages[1].text").value("TEST ON THE CHAPTER"));
        mockMvc.perform(get(EXPLANATIONS + 9002).header("Accept-Language", "fr")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.explanations.length()").value(1))
                .andExpect(jsonPath("$.data.explanations[0].passages.length()").value(2));
        mockMvc.perform(get(EXPLANATIONS + 9003)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_HADITH"));
        assertThat(jdbc.queryForObject("select obtained_on::text from content_source where code = ?", String.class, CODE))
                .isEqualTo("2026-12-31");
    }

    @Test
    @DisplayName("A hadith taken out and come again is joined again; a corrected file takes the place of the earlier one")
    void joinsAgain() throws Exception {
        // given
        CommentaryFile first = file("TEST ON TWO", 5);
        commentaryImport.run(folder, List.of(first));
        jdbc.update("delete from sunnah_hadith where pk_id = 9002");
        hadith(2);
        mockMvc.perform(get(EXPLANATIONS + 9002)).andExpect(status().isNotFound());
        // when
        commentaryImport.run(folder, List.of(first));
        // then
        mockMvc.perform(get(EXPLANATIONS + 9002)).andExpect(status().isOk());
        // when: a corrected file
        commentaryImport.run(folder, List.of(file("TEST CORRECTED", 5)));
        // then
        mockMvc.perform(get(EXPLANATIONS + 9002)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.explanations[0].passages[0].text").value("TEST CORRECTED"));
        assertThat(jdbc.queryForObject("select count(*) from hadith_commentary where code = ?", Integer.class, CODE)).isEqualTo(1);
    }

    @Test
    @DisplayName("A file that is missing, changed, of other counts, or of a collection that is not there writes nothing")
    void refuses() throws Exception {
        CommentaryFile good = file("TEST ONLY", 5);
        commentaryImport.run(folder, List.of(new CommentaryFile(CODE, good.file(), "0".repeat(64), "test-explained", 3, 5),
                new CommentaryFile(CODE, "none.json", good.sha256(), "test-explained", 3, 5),
                new CommentaryFile(CODE, good.file(), good.sha256(), "test-explained", 3, 6),
                new CommentaryFile(CODE, good.file(), good.sha256(), "test-none", 3, 5)));
        assertThat(jdbc.queryForObject("select count(*) from hadith_commentary where code = ?", Integer.class, CODE)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from content_source where code = ?", Integer.class, CODE)).isZero();
    }

    /**
     * Writes a made-up hadith.
     *
     * @param number its number; the first has the words HadeethEnc explains
     */
    private void hadith(int number) {
        jdbc.update("insert into sunnah_hadith (pk_id, collection_id, book_id, hadith_number, position, fetched_at) "
                + "values (?, 9001, 9001, ?, ?, now())", 9000 + number, String.valueOf(number), number);
        jdbc.update("insert into sunnah_hadith_text (hadith_id, language, body, sha256) values (?, 'ar', ?, 'x')", 9000 + number,
                number == 1 ? "<p>narrators " + WORDS + "</p>" : "TEST ONLY other words");
    }

    /**
     * Writes a made-up commentary: a passage on a chapter of the hadiths 1 and 2, then one on each, and a hadith that is not there.
     *
     * @param second what it says of the second
     * @param links  the links asked of it; right when 5
     * @return what is asked of it
     * @throws Exception if the file cannot be written
     */
    private CommentaryFile file(String second, int links) throws Exception {
        byte[] bytes = """
                {"code": "TEST_COMMENTARY", "collection": "test-explained", "title": "TEST TITLE", "author": "TEST AUTHOR",
                 "authorDied": 700, "edition": "TEST EDITION", "source": "https://example.test/", "obtainedOn": "2026-12-31",
                 "corrections": [], "passages": [
                 {"position": 1, "number": null, "volume": 1, "page": 3, "chapter": true, "text": "TEST ON THE CHAPTER",
                  "hadiths": [{"book": "1", "number": "1", "occurrence": 1}, {"book": "1", "number": "2", "occurrence": 1}]},
                 {"position": 2, "number": 1, "volume": 1, "page": 4, "chapter": false, "text": "TEST ON ONE",
                  "hadiths": [{"book": "1", "number": "1", "occurrence": 1}]},
                 {"position": 3, "number": 2, "volume": 1, "page": 5, "chapter": false, "text": "%s",
                  "hadiths": [{"book": "1", "number": "2", "occurrence": 1}, {"book": "1", "number": "77", "occurrence": 1}]}]}
                """.formatted(second).getBytes(StandardCharsets.UTF_8);
        String name = "commentary-" + ContentFiles.sha256(bytes) + ".json";
        Files.write(folder.resolve(name), bytes);
        return new CommentaryFile(CODE, name, ContentFiles.sha256(bytes), "test-explained", 3, links);
    }
}
