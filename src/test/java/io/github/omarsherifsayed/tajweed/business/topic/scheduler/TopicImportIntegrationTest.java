package io.github.omarsherifsayed.tajweed.business.topic.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.topic.scheduler.TopicImport.Passage;
import io.github.omarsherifsayed.tajweed.business.topic.scheduler.TopicManifest.Group;
import io.github.omarsherifsayed.tajweed.business.topic.scheduler.TopicManifest.Station;
import io.github.omarsherifsayed.tajweed.business.topic.scheduler.TopicManifest.Subject;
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
 * Proves the topics (F54) with a made-up collection and made-up explanations: the ayahs found by the marks of the texts, those
 * found by the words of an explanation, the two kept apart, a station without anything left out, a subject under review not shown.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TopicImportIntegrationTest {

    /** The path of the subject shown. */
    private static final String PATH = "/v1/topics/test-subject";

    /** The import. */
    @Autowired
    private TopicImport topicImport;

    /** Finds the chapters. */
    @Autowired
    private ChapterKeys chapterKeys;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbc;

    /** Writes the made-up collection, of one book with two chapters, and the made-up explanations. */
    @BeforeEach
    void write() {
        clean();
        int collection = key("insert into sunnah_collection (name, position, has_books, has_chapters) "
                + "values ('testonly', 900, true, true) returning pk_id");
        jdbc.update("insert into sunnah_collection_text (collection_id, language, title) values (?, 'ar', 'TEST COLLECTION')", collection);
        int book = key("insert into sunnah_book (collection_id, book_number, position) values (?, '7', 1) returning pk_id", collection);
        jdbc.update("insert into sunnah_book_text (book_id, language, name) values (?, 'ar', 'TEST BOOK')", book);
        chapter(collection, book, 1, "TEST CHAPTER <a href=\"https://quran.com/112/1-2\">x</a>",
                "TEST ONLY [quran sura=\"112\" aya_start=\"1\" aya_end=\"1\"]x[/quran] [quran sura=\"99\" aya_start=\"2\" aya_end=\"2\"]"
                        + " [quran sura=\"2\" aya_start=\"1\" aya_end=\"200\"] [quran sura=\"112\" aya_start=\"4\" aya_end=\"9\"]");
        chapter(collection, book, 2, "TEST OTHER CHAPTER", "TEST ONLY");
        jdbc.update("insert into book (pk_id, code, kind, title, author, edition, source_url, sha256) values (9000, 'TEST_KNOWLEDGE', "
                + "'KNOWLEDGE', 'TEST KNOWLEDGE', 'TEST AUTHOR', 'TEST ONLY', 'https://example.test/', repeat('0', 64))");
        jdbc.update("insert into book_chapter (book_id, position, title, page) values (9000, 1, 'TEST FIRST', 1), (9000, 2, 'TEST SECOND', 2)");
        jdbc.update("insert into book_item (chapter_id, position, text, page) select pk_id, n, 'TEST ONLY  text ' || n || repeat(' word', 60), 1 "
                + "from book_chapter, generate_series(1, 3) n where book_id = 9000 and position = 1");
        // The made-up books of the tafsir test may still be here: the tests share one database.
        jdbc.update("delete from tafsir where pk_id = ?", TopicImport.MUYASSAR);
        jdbc.update("insert into tafsir (pk_id, provider, name_ar, name_en, language, sort_order) "
                + "values (?, 'QURAN_FOUNDATION', 'TEST TAFSIR', 'TEST TAFSIR', 'arabic', 900)", TopicImport.MUYASSAR);
        explanation(1, 113, 1, 1, "<p>نَصّ تجريبي ألف</p>");
        explanation(2, 113, 2, 2, "نص تجريبي ألف!");
        explanation(3, 114, 1, 3, "نص تجريبي باء");
        explanation(4, 112, 1, 1, "نص تجريبي باء");
        explanation(5, 111, 1, 1, "نص تجريبي جيم");
    }

    /** Takes them out again, and writes the topics of the application back: the other tests read the same database. */
    @AfterEach
    void clean() {
        jdbc.update("delete from sunnah_collection where name = 'testonly'");
        jdbc.update("delete from tafsir where pk_id = ? and name_ar = 'TEST TAFSIR'", TopicImport.MUYASSAR);
        jdbc.update("delete from book_item where chapter_id in (select pk_id from book_chapter where book_id = 9000)");
        jdbc.update("delete from book_chapter where book_id = 9000");
        jdbc.update("delete from book where pk_id = 9000");
        jdbc.update("delete from hadith_chapter where section_id in (select pk_id from hadith_section where book_id = 9000)");
        jdbc.update("delete from hadith_section where book_id = 9000");
        jdbc.update("delete from hadith_book where pk_id = 9000");
        topicImport.onReady();
    }

    @Test
    @DisplayName("A chapter of an introduction, which has no number, is found by 0 and not by another number")
    void introduction() {
        // given
        jdbc.update("insert into hadith_book (pk_id, code, title, author, edition, source_url, sha256) values (9000, 'TEST_HADITH', "
                + "'TEST HADITH', 'TEST AUTHOR', 'TEST ONLY', 'https://example.test/', repeat('0', 64))");
        int introduction = key("insert into hadith_section (book_id, position, title) values (9000, 1, 'TEST INTRODUCTION') returning pk_id");
        int first = key("insert into hadith_section (book_id, position, number_in_book, title) values (9000, 2, 1, 'TEST 1') returning pk_id");
        int inIntroduction = key("insert into hadith_chapter (section_id, position) values (?, 1) returning pk_id", introduction);
        int inFirst = key("insert into hadith_chapter (section_id, position) values (?, 1) returning pk_id", first);
        // when, then
        assertThat(chapterKeys.find("TEST_HADITH/0/1")).get().extracting(ChapterKeys.Found::id).isEqualTo(inIntroduction);
        assertThat(chapterKeys.find("TEST_HADITH/1/1")).get().extracting(ChapterKeys.Found::id).isEqualTo(inFirst);
        assertThat(chapterKeys.find("TEST_HADITH/2/1")).isEmpty();
    }

    @Test
    @DisplayName("A subject shows its path: a station without anything is left out, a subject under review is not shown")
    void subject() throws Exception {
        // when
        topicImport.run(manifest("112:1"));
        // then
        mockMvc.perform(get("/v1/topics")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.groups.length()").value(1))
                .andExpect(jsonPath("$.data.groups[0].topics.length()").value(2))
                .andExpect(jsonPath("$.data.groups[0].topics[0].hadiths").value(2))
                .andExpect(jsonPath("$.data.groups[0].topics[0].passages").value(3))
                .andExpect(jsonPath("$.data.groups[0].topics[0].opening.surah").value(112))
                .andExpect(jsonPath("$.data.groups[0].topics[1].opening").isEmpty());
        mockMvc.perform(get("/v1/topics/names")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].code").isNotEmpty())
                .andExpect(jsonPath("$.data[0].nameAr").isNotEmpty());
        mockMvc.perform(get(PATH)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stations.length()").value(2))
                .andExpect(jsonPath("$.data.stations[1].position").value(2))
                .andExpect(jsonPath("$.data.stations[1].title").value("TEST STATION 3"))
                .andExpect(jsonPath("$.data.stations[0].books[0].titleAr").value("TEST COLLECTION"))
                .andExpect(jsonPath("$.data.books[0].hadiths").value(2))
                .andExpect(jsonPath("$.data.tafsirName").value("TEST TAFSIR"))
                .andExpect(jsonPath("$.data.surahs.length()").value(3))
                .andExpect(jsonPath("$.data.surahs[1].surah").value(113))
                .andExpect(jsonPath("$.data.surahs[1].ayahs").value(2))
                .andExpect(jsonPath("$.data.links.length()").value(1))
                .andExpect(jsonPath("$.data.links[0].code").value("test-linked"));
        mockMvc.perform(get("/v1/topics/test-draft")).andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/topics/none")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_TOPIC"));
    }

    @Test
    @DisplayName("A station gives the ayahs quoted in its chapters and those an explanation names, apart, then its chapters whole")
    void station() throws Exception {
        // when
        topicImport.run(manifest("112:1"));
        // then: what the list names comes first; 112:1 lies in 112:1-2; a mark of 200 ayahs, or past the surah's end, is no passage;
        // the mark 99:2 is written beside the words of 99:1
        mockMvc.perform(get(PATH + "/stations/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.path.length()").value(2))
                .andExpect(jsonPath("$.data.quoted.length()").value(3))
                .andExpect(jsonPath("$.data.quoted[1].ayahTo").value(2))
                .andExpect(jsonPath("$.data.quoted[1].tafsir[0]").value("نص تجريبي باء"))
                .andExpect(jsonPath("$.data.quoted[2].surah").value(99))
                .andExpect(jsonPath("$.data.quoted[2].ayahs[0].text").value(org.hamcrest.Matchers.startsWith("إِذَا")))
                .andExpect(jsonPath("$.data.explained.length()").value(1))
                .andExpect(jsonPath("$.data.explained[0].surah").value(114))
                .andExpect(jsonPath("$.data.explained[0].ayahTo").value(3))
                .andExpect(jsonPath("$.data.chapters.length()").value(1))
                .andExpect(jsonPath("$.data.chapters[0].place.collection").value("testonly"))
                .andExpect(jsonPath("$.data.chapters[0].place.book.number").value("7"))
                .andExpect(jsonPath("$.data.chapters[0].texts[0].intro").value("TEST INTRO"))
                .andExpect(jsonPath("$.data.chapters[0].hadiths.length()").value(1))
                .andExpect(jsonPath("$.data.scholars").isEmpty())
                .andExpect(jsonPath("$.data.links[0].code").value("test-linked"))
                .andExpect(jsonPath("$.data.credits.length()").value(2));
        mockMvc.perform(get(PATH + "/stations/2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quoted").isEmpty())
                .andExpect(jsonPath("$.data.explained").isEmpty())
                .andExpect(jsonPath("$.data.chapters.length()").value(1))
                .andExpect(jsonPath("$.data.scholars.length()").value(1))
                .andExpect(jsonPath("$.data.scholars[0].book").value("TEST_KNOWLEDGE"))
                .andExpect(jsonPath("$.data.scholars[0].author").value("TEST AUTHOR"))
                .andExpect(jsonPath("$.data.scholars[0].number").value(2))
                .andExpect(jsonPath("$.data.scholars[0].title").value("TEST SECOND"))
                .andExpect(jsonPath("$.data.scholars[0].itemFrom").isEmpty())
                .andExpect(jsonPath("$.data.scholars[0].opening").isEmpty())
                .andExpect(jsonPath("$.data.credits.length()").value(1));
        mockMvc.perform(get(PATH + "/stations/3")).andExpect(status().isNotFound());
        mockMvc.perform(get(PATH + "/stations/0")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A station may point to some texts of a scholar's chapter, by their places and opening words; texts the chapter lacks are left out")
    void texts() throws Exception {
        // when: the chapter holds three texts
        topicImport.run(manifest("112:1"));
        // then
        mockMvc.perform(get("/v1/topics/test-linked/stations/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scholars.length()").value(2))
                .andExpect(jsonPath("$.data.scholars[0].title").value("TEST FIRST"))
                .andExpect(jsonPath("$.data.scholars[0].itemFrom").value(2))
                .andExpect(jsonPath("$.data.scholars[0].itemTo").value(3))
                .andExpect(jsonPath("$.data.scholars[0].opening").value(org.hamcrest.Matchers.startsWith("TEST ONLY text 2 word")))
                .andExpect(jsonPath("$.data.scholars[0].opening").value(org.hamcrest.Matchers.endsWith(" word")))
                .andExpect(jsonPath("$.data.scholars[0].opening").value(org.hamcrest.Matchers.matchesPattern(".{200,260}")))
                .andExpect(jsonPath("$.data.scholars[1].itemFrom").value(1))
                .andExpect(jsonPath("$.data.scholars[1].itemTo").value(1));
    }

    @Test
    @DisplayName("The ayahs whose explanation names the subject: neighbours with one explanation are one passage; one surah alone")
    void ayahs() throws Exception {
        // when
        topicImport.run(manifest("112:1"));
        // then
        mockMvc.perform(get(PATH + "/ayahs").param("size", "2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.passages.length()").value(2))
                .andExpect(jsonPath("$.data.passages[1].surah").value(113))
                .andExpect(jsonPath("$.data.passages[1].ayahFrom").value(1))
                .andExpect(jsonPath("$.data.passages[1].ayahTo").value(2))
                .andExpect(jsonPath("$.data.passages[1].tafsir.length()").value(1));
        mockMvc.perform(get(PATH + "/ayahs").param("surah", "114")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get(PATH + "/ayahs").param("surah", "115")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Written again, the rows are the same; an opening its chapters do not quote is not shown; a wrong list changes nothing")
    void again() throws Exception {
        // given
        topicImport.run(manifest("112:1"));
        int rows = jdbc.queryForObject("select count(*) from topic_ayah", Integer.class);
        // when
        topicImport.run(manifest("112:1"));
        // then
        assertThat(jdbc.queryForObject("select count(*) from topic_ayah", Integer.class)).isEqualTo(rows);
        // when
        topicImport.run(new TopicManifest(List.of(new Group("g", "TEST GROUP")), List.of(new Subject("x", "no-group", "X", "REVIEWED",
                null, null, List.of(), List.of())), Map.of()));
        // then
        mockMvc.perform(get(PATH)).andExpect(status().isOk());
        // when
        topicImport.run(manifest("114:1"));
        // then
        mockMvc.perform(get(PATH)).andExpect(jsonPath("$.data.topic.opening").isEmpty());
    }

    @Test
    @DisplayName("The list of the application can be read: its links and its groups are there, its chapters' keys have three parts, or two for a scholar's book, which comes last, and each corrected mark is of a chapter of it")
    void list() {
        // when
        TopicManifest manifest = TopicManifest.read();
        // then
        List<String> codes = manifest.topics().stream().map(Subject::code).toList();
        assertThat(codes).doesNotHaveDuplicates().contains("day-of-judgement", "paradise", "fire", "prayer", "heavens",
                "earth", "trade", "lands");
        assertThat(manifest.groups()).hasSize(11).extracting(Group::code).containsAll(manifest.topics().stream().map(Subject::group).toList());
        assertThat(manifest.marks()).allSatisfy((key, meant) -> {
            assertThat(manifest.topics()).anySatisfy(t -> assertThat(t.stations()).anySatisfy(s -> assertThat(s.chapters()).contains(key)));
            assertThat(meant).isNotEmpty().allSatisfy((marked, written) -> assertThat(Passage.of(marked)).isNotEqualTo(Passage.of(written)));
        });
        assertThat(manifest.topics()).allSatisfy(t -> {
            assertThat(codes).containsAll(t.links());
            assertThat(t.stations()).extracting(Station::title).doesNotHaveDuplicates().doesNotContainNull();
            assertThat(t.stations()).allSatisfy(s -> {
                List<Integer> parts = s.chapters().stream().map(k -> k.split("/").length).toList();
                // a land no hadith is of has the scholars' chapters alone
                assertThat(parts).isNotEmpty().isSubsetOf(3, 2)
                        .isSortedAccordingTo(java.util.Comparator.reverseOrder());
                assertThat(s.chapters()).doesNotHaveDuplicates();
            });
        });
    }

    @Test
    @DisplayName("A passage inside another is dropped, the others keep their order")
    void distinct() {
        // when, then
        assertThat(TopicImport.distinct(List.of(new Passage(2, 5, 5), new Passage(1, 1, 1), new Passage(2, 4, 6), new Passage(1, 1, 1))))
                .containsExactly(new Passage(1, 1, 1), new Passage(2, 4, 6));
    }

    /**
     * A made-up list: a subject shown with three stations, the second without anything; one linked to it; one under review.
     *
     * @param opening the first one's opening
     * @return the list
     */
    private static TopicManifest manifest(String opening) {
        return new TopicManifest(List.of(new Group("test-group", "TEST GROUP")), List.of(
                new Subject("test-subject", "test-group", "TEST SUBJECT", "REVIEWED", opening, "الف|باء", List.of("test-linked", "test-draft"),
                        List.of(new Station("TEST STATION 1", "باء|جيم", List.of("111:1"), List.of("test-linked"), List.of("110:1-2"),
                                        List.of("testonly/7/1.00")),
                                new Station("TEST STATION 2", null, null, null, null, List.of("testonly/7/9.00", "NO_BOOK/1/1")),
                                new Station("TEST STATION 3", null, null, null, null, List.of("testonly/7/2.00", "TEST_KNOWLEDGE/2", "TEST_KNOWLEDGE/9")))),
                new Subject("test-linked", "test-group", "TEST LINKED", "REVIEWED", null, null, List.of(),
                        List.of(new Station("TEST STATION", null, null, null, null, List.of("testonly/7/2.00", "TEST_KNOWLEDGE/1:2-3",
                                "TEST_KNOWLEDGE/1:1", "TEST_KNOWLEDGE/1:3-4", "TEST_KNOWLEDGE/1:3-2", "TEST_KNOWLEDGE/2:1")))),
                new Subject("test-draft", "test-group", "TEST DRAFT", "DRAFT", null, null, List.of(),
                        List.of(new Station("TEST STATION", null, null, null, null, List.of("testonly/7/2.00"))))),
                Map.of("testonly/7/1.00", Map.of("99:2", "99:1")));
    }

    /**
     * Writes a chapter with one hadith.
     *
     * @param collection its collection
     * @param book       its book
     * @param n          its place
     * @param title      its title
     * @param body       the hadith
     */
    private void chapter(int collection, int book, int n, String title, String body) {
        int chapter = key("insert into sunnah_chapter (book_id, chapter_key, position) values (?, ?, ?) returning pk_id", book, n + ".00", n);
        jdbc.update("insert into sunnah_chapter_text (chapter_id, language, chapter_number, chapter_title, intro) "
                + "values (?, 'ar', '1', ?, 'TEST INTRO')", chapter, title);
        int hadith = key("insert into sunnah_hadith (collection_id, book_id, chapter_id, hadith_number, position, fetched_at) "
                + "values (?, ?, ?, ?, ?, now()) returning pk_id", collection, book, chapter, String.valueOf(n), n);
        jdbc.update("insert into sunnah_hadith_text (hadith_id, language, body, sha256) values (?, 'ar', ?, 'x')", hadith, body);
    }

    /**
     * Writes an explanation.
     *
     * @param record its number at its source
     * @param surah  the surah
     * @param from   the first ayah
     * @param to     the last ayah
     * @param text   the text
     */
    private void explanation(int record, int surah, int from, int to, String text) {
        jdbc.update("insert into tafsir_text (tafsir_id, source_record_id, ayah_id, ayah_to_id, text, synced_at) values (?, ?, "
                + "(select pk_id from ayah where surah_id = ? and number_in_surah = ?), "
                + "(select pk_id from ayah where surah_id = ? and number_in_surah = ?), ?, now())", TopicImport.MUYASSAR, record, surah, from,
                surah, to, text);
    }

    /**
     * Writes a row.
     *
     * @param sql  the statement
     * @param args its values
     * @return the row's key
     */
    private int key(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }
}
