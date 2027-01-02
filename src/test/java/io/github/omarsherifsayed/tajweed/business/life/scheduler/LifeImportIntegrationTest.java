package io.github.omarsherifsayed.tajweed.business.life.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.life.scheduler.LifeManifest.Group;
import io.github.omarsherifsayed.tajweed.business.life.scheduler.LifeManifest.Life;
import io.github.omarsherifsayed.tajweed.business.life.scheduler.LifeManifest.Link;
import io.github.omarsherifsayed.tajweed.business.life.service.LifePart;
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
 * Proves the Lives (F20, F55, F22, F21, F51) with made-up books: an event without chapters left out, a date kept only when its words stand in
 * its chapter, the places of the Quran joined, a life under review not shown; and that the application's own list holds together.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LifeImportIntegrationTest {

    /** The import. */
    @Autowired
    private LifeImport lifeImport;

    /** The API. */
    @Autowired
    private MockMvc mockMvc;

    /** The database. */
    @Autowired
    private JdbcTemplate jdbc;

    /** Writes a made-up collection of one chapter, and two made-up books that take the places of Ibn Hisham's and of Ibn al-Qayyim's. */
    @BeforeEach
    void write() {
        clean();
        int collection = key("insert into sunnah_collection (name, position, has_books, has_chapters) "
                + "values ('testlives', 901, true, true) returning pk_id");
        jdbc.update("insert into sunnah_collection_text (collection_id, language, title) values (?, 'ar', 'TEST COLLECTION')", collection);
        int book = key("insert into sunnah_book (collection_id, book_number, position) values (?, '7', 1) returning pk_id", collection);
        jdbc.update("insert into sunnah_book_text (book_id, language, name) values (?, 'ar', 'TEST BOOK')", book);
        int chapter = key("insert into sunnah_chapter (book_id, chapter_key, position) values (?, '1.00', 1) returning pk_id", book);
        jdbc.update("insert into sunnah_chapter_text (chapter_id, language, chapter_number, chapter_title) values (?, 'ar', '1', 'TEST CHAPTER')", chapter);
        for (int n = 1; n < 3; n++) {
            int hadith = key("insert into sunnah_hadith (collection_id, book_id, chapter_id, hadith_number, position, fetched_at) "
                    + "values (?, ?, ?, ?, ?, now()) returning pk_id", collection, book, chapter, String.valueOf(n), n);
            jdbc.update("insert into sunnah_hadith_text (hadith_id, language, body, sha256) values (?, 'ar', 'TEST ONLY', 'x')", hadith);
        }
        book(9001, "TEST_FIRST", "TEST FIRST AUTHOR");
        book(9002, "TEST_SECOND", "TEST SECOND AUTHOR");
        int first = chapter(9001, 1, "TEST OPENING words\n of the chapter in the TEST YEAR FOUR");
        int second = chapter(9001, 2, "TEST ONLY");
        int other = chapter(9002, 1, "TEST ONLY in the TEST YEAR FIVE");
        quoted(first, 1, 2, 5, 7);
        quoted(first, 2, 114, 1, 1);
        quoted(second, 1, 2, 7, 9);
        quoted(second, 2, 2, 10, 10);
        quoted(other, 1, 3, 1, 1);
    }

    /** Takes them out again, and writes the Lives of the application back: the other tests read the same database. */
    @AfterEach
    void clean() {
        jdbc.update("delete from sunnah_collection where name = 'testlives'");
        jdbc.update("delete from book_quran_passage where item_id in (select i.pk_id from book_item i join book_chapter c on c.pk_id = i.chapter_id "
                + "where c.book_id in (9001, 9002))");
        jdbc.update("delete from book_item where chapter_id in (select pk_id from book_chapter where book_id in (9001, 9002))");
        jdbc.update("delete from book_chapter where book_id in (9001, 9002)");
        jdbc.update("delete from book where pk_id in (9001, 9002)");
        lifeImport.onReady();
    }

    @Test
    @DisplayName("Every part gives its lives counted: an event without chapters is left out, a life under review is not shown")
    void lives() throws Exception {
        // when
        lifeImport.run(manifest(), teachers());
        // then
        mockMvc.perform(get("/v1/lives")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.parts.length()").value(4))
                .andExpect(jsonPath("$.data.parts[0].part").value("prophets"))
                .andExpect(jsonPath("$.data.parts[0].lives.length()").value(2))
                .andExpect(jsonPath("$.data.parts[0].lives[0].surahs.length()").value(2))
                .andExpect(jsonPath("$.data.parts[0].lives[0].surahs[0].ayahs").value(3))
                .andExpect(jsonPath("$.data.parts[1].groups[0].chapterTo").value(2))
                .andExpect(jsonPath("$.data.parts[1].lives.length()").value(2))
                .andExpect(jsonPath("$.data.parts[1].lives[0].hadiths").value(2))
                .andExpect(jsonPath("$.data.parts[1].lives[0].chapters").value(3))
                .andExpect(jsonPath("$.data.parts[1].lives[0].books.length()").value(3))
                .andExpect(jsonPath("$.data.parts[1].lives[0].books[0].kind").value("COLLECTION"))
                .andExpect(jsonPath("$.data.parts[1].lives[0].books[0].titleAr").value("TEST COLLECTION"))
                .andExpect(jsonPath("$.data.parts[3].lives[0].diedAh").value(700))
                .andExpect(jsonPath("$.data.parts[3].lives[0].books.length()").value(2))
                .andExpect(jsonPath("$.data.parts[3].lives[0].books[1].code").value("TEST_SECOND"));
        mockMvc.perform(get("/v1/lives/names")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].part").value("prophets"))
                .andExpect(jsonPath("$.data[0].lives.length()").value(2))
                .andExpect(jsonPath("$.data[1].lives[1].code").value("last"))
                .andExpect(jsonPath("$.data[3].lives.length()").value(1));
        mockMvc.perform(get("/v1/lives/scholars/draft")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_LIFE"));
        mockMvc.perform(get("/v1/lives/none")).andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/lives/none/first")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("An event gives its hadiths, its chapters with their first words, its dates in the books' words, and the joined places of its first book")
    void event() throws Exception {
        // when
        lifeImport.run(manifest(), teachers());
        // then: 2:5-7, 2:7-9 and 2:10 touch; the second book's place is not of the first; the third date's words are not in its chapter
        mockMvc.perform(get("/v1/lives/seerah/first")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.position").value(1))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.path.length()").value(2))
                .andExpect(jsonPath("$.data.previous").isEmpty())
                .andExpect(jsonPath("$.data.next.code").value("last"))
                .andExpect(jsonPath("$.data.groups[0].code").value("stage"))
                .andExpect(jsonPath("$.data.quoted.length()").value(2))
                .andExpect(jsonPath("$.data.quoted[0].ayahFrom").value(5))
                .andExpect(jsonPath("$.data.quoted[0].ayahTo").value(10))
                .andExpect(jsonPath("$.data.hadithChapters.length()").value(1))
                .andExpect(jsonPath("$.data.hadithChapters[0].hadiths.length()").value(2))
                .andExpect(jsonPath("$.data.chapters.length()").value(3))
                .andExpect(jsonPath("$.data.chapters[0].opening").value("TEST OPENING words of the chapter in the TEST YEAR FOUR"))
                .andExpect(jsonPath("$.data.chapters[0].words").value(11))
                .andExpect(jsonPath("$.data.chapters[2].author").value("TEST SECOND AUTHOR"))
                .andExpect(jsonPath("$.data.life.dates.length()").value(1))
                .andExpect(jsonPath("$.data.life.dates[0].words").value("in the TEST YEAR FOUR"))
                .andExpect(jsonPath("$.data.life.dates[0].author").value("TEST FIRST AUTHOR"));
    }

    @Test
    @DisplayName("A prophet's page gives the ayahs of his name and the kinships on either side; a part's page its groups' hadiths")
    void prophet() throws Exception {
        // when
        lifeImport.run(manifest(), teachers());
        // then
        mockMvc.perform(get("/v1/lives/prophets/son")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.named.length()").value(1))
                .andExpect(jsonPath("$.data.named[0].ayahs[0].number").value(5))
                .andExpect(jsonPath("$.data.links.length()").value(1))
                .andExpect(jsonPath("$.data.links[0].life").value("father"))
                .andExpect(jsonPath("$.data.links[0].kind").value("CHILD"))
                .andExpect(jsonPath("$.data.links[0].passage.surah").value(14))
                .andExpect(jsonPath("$.data.next").isEmpty());
        mockMvc.perform(get("/v1/lives/prophets")).andExpect(jsonPath("$.data.links.length()").value(1));
        mockMvc.perform(get("/v1/lives/companions")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hadiths.length()").value(1))
                .andExpect(jsonPath("$.data.hadiths[0].group").value("ten"))
                .andExpect(jsonPath("$.data.hadiths[0].hadith.hadith.number").value("2"))
                .andExpect(jsonPath("$.data.hadiths[0].hadith.place.collection").value("testlives"));
        mockMvc.perform(get("/v1/lives/passages/112/1/4")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.passage.ayahs.length()").value(4));
        mockMvc.perform(get("/v1/lives/passages/112/1/5")).andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/lives/passages/112/3/2")).andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/lives/passages/115/1/1")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Who learnt from whom is told with the book's own words, for everyone and for one life; a link to a book or a life not here is left out")
    void whoLearntFromWhom() throws Exception {
        // when
        lifeImport.run(manifest(), teachers());
        // then
        mockMvc.perform(get("/v1/lives/teachers")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.links.length()").value(1))
                .andExpect(jsonPath("$.data.links[0].student").value("seerah/last"))
                .andExpect(jsonPath("$.data.links[0].teacher").value("prophets/father"))
                .andExpect(jsonPath("$.data.links[0].manner").value("STUDIED"))
                .andExpect(jsonPath("$.data.links[0].author").value("TEST FIRST AUTHOR"))
                .andExpect(jsonPath("$.data.links[0].quote").value("words of the chapter"))
                .andExpect(jsonPath("$.data.people.length()").value(2))
                .andExpect(jsonPath("$.data.people[0].key").value("prophets/father"));
        mockMvc.perform(get("/v1/lives/prophets/father/teachers")).andExpect(jsonPath("$.data.links.length()").value(1));
        mockMvc.perform(get("/v1/lives/prophets/son/teachers")).andExpect(status().isOk()).andExpect(jsonPath("$.data.people.length()").value(0));
        mockMvc.perform(get("/v1/lives/prophets/none/teachers")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("The list of teachers names lives that are there, no man is his own teacher, and the ten readers reach the Prophet")
    void tree() {
        // when
        List<TeacherManifest.Link> links = TeacherManifest.read().links();
        // then
        List<String> lives = LifeManifest.read().lives().stream().map(l -> l.part() + "/" + l.code()).toList();
        assertThat(links).hasSize(231).allSatisfy(l -> {
            assertThat(lives).contains(l.student(), l.teacher());
            assertThat(l.student()).isNotEqualTo(l.teacher());
            assertThat(l.words().getFirst()).isPositive().isLessThanOrEqualTo(l.words().getLast());
        });
        assertThat(links).extracting(l -> l.student() + l.teacher() + l.manner() + l.place()).doesNotHaveDuplicates();
        for (String reader : List.of("nafi", "ibnkathir-makki", "abuamr", "ibnamir", "asim", "hamzah-zayyat", "kisai", "abujafar", "yaqub-hadrami", "khalaf")) {
            List<String> reached = new java.util.ArrayList<>(List.of("SCHOLAR/" + reader));
            for (int i = 0; i < reached.size(); i++) {
                String at = reached.get(i);
                links.stream().filter(l -> l.student().equals(at) && "STUDIED".equals(l.manner()) && !reached.contains(l.teacher())).map(TeacherManifest.Link::teacher)
                        .forEach(t -> {
                            if (!reached.contains(t)) {
                                reached.add(t);
                            }
                        });
            }
            assertThat(reached).as(reader).contains("PROPHET/muhammad");
        }
    }

    @Test
    @DisplayName("Written again, the rows are the same; a wrong list changes nothing")
    void again() {
        // given
        lifeImport.run(manifest(), teachers());
        int rows = count("life_chapter");
        // when
        lifeImport.run(manifest(), teachers());
        // then
        assertThat(count("life_chapter")).isEqualTo(rows);
        // when
        lifeImport.run(new LifeManifest(List.of(), List.of(life(LifePart.SCHOLAR, "x", List.of("no-group"), null, null, null, null, null))), teachers());
        // then
        assertThat(count("life_chapter")).isEqualTo(rows);
    }

    @Test
    @DisplayName("The list of the application holds together, and each prophet's name stands in every ayah it gives him")
    void list() {
        // when
        LifeManifest manifest = LifeManifest.read();
        // then
        assertThat(manifest.lives()).extracting(l -> l.part() + "/" + l.code()).doesNotHaveDuplicates().hasSize(448)
                .contains("PROPHET/adam", "SEERAH/badr", "COMPANION/abu-bakr", "SCHOLAR/ibnqayyim");
        List<String> groups = manifest.groups().stream().map(g -> g.part() + "/" + g.code()).toList();
        assertThat(groups).doesNotHaveDuplicates().hasSize(38);
        List<String> stages = manifest.groups().stream().filter(g -> g.part() == LifePart.SEERAH && g.from() != null).map(Group::code).toList();
        assertThat(manifest.lives()).allSatisfy(l -> {
            assertThat(groups).containsAll(l.groups().stream().map(g -> l.part() + "/" + g).toList());
            if (l.chapters() != null) {
                List<Integer> parts = l.chapters().stream().map(k -> k.split("/").length).toList();
                assertThat(l.chapters()).doesNotHaveDuplicates();
                assertThat(parts).isSortedAccordingTo(java.util.Comparator.reverseOrder());
            }
            if (l.dates() != null) {
                assertThat(l.chapters()).containsAll(l.dates().keySet());
            }
            if (l.part() == LifePart.SEERAH) {
                assertThat(stages).contains(l.groups().getFirst());
                assertThat(l.groups().stream().skip(1)).allMatch("battles"::equals);
            }
            if (l.names() != null) {
                String name = letters(l.nameAr().substring(l.nameAr().lastIndexOf(' ') + 1));
                assertThat(l.names()).isNotEmpty().allSatisfy(key -> {
                    int[] at = LifeImport.numbers(key);
                    String ayah = letters(jdbc.queryForObject("select text_uthmani from ayah where surah_id = ? and number_in_surah = ?",
                            String.class, at[0], at[1]));
                    assertThat(ayah.split(name, -1).length - 1).as("%s in %s", l.code(), key).isGreaterThanOrEqualTo(at.length > 2 ? at[2] : 1);
                });
            }
        });
        // the stages of the Seerah cover Ibn Hisham's chapters without a gap
        List<Group> covered = manifest.groups().stream().filter(g -> g.part() == LifePart.SEERAH && g.from() != null).toList();
        for (int i = 1; i < covered.size(); i++) {
            assertThat(covered.get(i).from()).isEqualTo(covered.get(i - 1).to() + 1);
        }
        assertThat(covered.getLast().to()).isEqualTo(264);
    }

    /**
     * The letters of a word as the Uthmani and the common spelling share them: no marks, no alif, no hamza, one yaa, and Ibrahim
     * with the yaa that al-Baqarah writes him without.
     *
     * @param text the text
     * @return its letters and spaces
     */
    private static String letters(String text) {
        return text.replaceAll("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640اأإآٱء]", "").replace('ى', 'ي').replace("وو", "و").replace("برهم", "برهيم");
    }

    /**
     * Who learnt from whom, made up: one link that is there, one whose book is not, and one whose student is not.
     *
     * @return the list
     */
    private static TeacherManifest teachers() {
        return new TeacherManifest("TEST ONLY", List.of(
                new TeacherManifest.Link("SEERAH/last", "PROPHET/father", "STUDIED", "TEST_FIRST/1:1", List.of(3, 6)),
                new TeacherManifest.Link("SEERAH/last", "PROPHET/father", "STUDIED", "TEST_NONE/1:1", List.of(1, 1)),
                new TeacherManifest.Link("SEERAH/none", "PROPHET/father", "STUDIED", "TEST_FIRST/1:1", List.of(1, 1))));
    }

    /**
     * A made-up list.
     *
     * @return the list
     */
    private static LifeManifest manifest() {
        return new LifeManifest(List.of(new Group(LifePart.SEERAH, "stage", "TEST STAGE", 1, 2, null),
                new Group(LifePart.SEERAH, "battles", "TEST BATTLES", null, null, null),
                new Group(LifePart.COMPANION, "ten", "TEST TEN", null, null, List.of("testlives/2", "testlives/99")),
                new Group(LifePart.SCHOLAR, "group", "TEST GROUP", null, null, null)), List.of(
                life(LifePart.PROPHET, "father", List.of(), List.of("2:124x2", "2:125", "14:35"), null, null, List.of(new Link("son", "CHILD", "14:39")), null),
                life(LifePart.PROPHET, "son", List.of(), List.of("2:5"), null, null, null, null),
                life(LifePart.SEERAH, "first", List.of("stage", "battles"), null, List.of("testlives/7/1.00", "TEST_FIRST/1", "TEST_FIRST/2", "TEST_SECOND/1", "TEST_SECOND/9"),
                        Map.of("TEST_FIRST/1", "in the TEST YEAR FOUR", "TEST_SECOND/1", "in the TEST YEAR SIX"), null, null),
                life(LifePart.SEERAH, "missing", List.of("stage"), null, List.of("TEST_FIRST/9"), null, null, null),
                life(LifePart.SEERAH, "last", List.of("stage"), null, List.of("TEST_FIRST/2"), null, null, null),
                life(LifePart.COMPANION, "person", List.of("ten"), null, List.of("testlives/7/1.00"), null, null, null),
                life(LifePart.SCHOLAR, "scholar", List.of("group"), null, null, null, null, List.of("testlives", "TEST_SECOND", "NO_BOOK")),
                new Life(LifePart.SCHOLAR, "draft", "TEST DRAFT", null, "DRAFT", List.of("group"), null, null, null, null, null)));
    }

    /**
     * A made-up life that may be shown.
     *
     * @param part     its part
     * @param code     its code
     * @param groups   its groups
     * @param names    the ayahs of the name
     * @param chapters its chapters
     * @param dates    its dates
     * @param links    its kinships
     * @param books    its books
     * @return the life
     */
    private static Life life(LifePart part, String code, List<String> groups, List<String> names, List<String> chapters, Map<String, String> dates,
                             List<Link> links, List<String> books) {
        return new Life(part, code, "TEST " + code, part == LifePart.SCHOLAR ? 700 : null, "REVIEWED", groups, names, chapters, dates, links, books);
    }

    /**
     * Writes a book.
     *
     * @param id     its key
     * @param code   its code
     * @param author its author
     */
    private void book(int id, String code, String author) {
        jdbc.update("insert into book (pk_id, code, kind, title, author, edition, source_url, sha256) values (?, ?, "
                + "'KNOWLEDGE', 'TEST KNOWLEDGE', ?, 'TEST ONLY', 'https://example.test/', repeat('0', 64))", id, code, author);
    }

    /**
     * Writes a chapter of one text.
     *
     * @param book the book
     * @param n    its place
     * @param text the text
     * @return the text's row
     */
    private int chapter(int book, int n, String text) {
        int chapter = key("insert into book_chapter (book_id, position, title) values (?, ?, 'TEST TITLE') returning pk_id", book, n);
        return key("insert into book_item (chapter_id, position, text) values (?, 1, ?) returning pk_id", chapter, text);
    }

    /**
     * Writes a passage quoted in a text.
     *
     * @param item  the text's row
     * @param n     its place there
     * @param surah the surah
     * @param from  the first ayah
     * @param to    the last ayah
     */
    private void quoted(int item, int n, int surah, int from, int to) {
        jdbc.update("insert into book_quran_passage (item_id, occurrence, surah_id, ayah_from, ayah_to) values (?, ?, ?, ?, ?)", item, n, surah, from, to);
    }

    /**
     * How many rows a table has.
     *
     * @param table the table
     * @return its rows
     */
    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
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
