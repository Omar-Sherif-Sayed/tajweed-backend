package io.github.omarsherifsayed.tajweed.business.hadith.scheduler;

import io.github.omarsherifsayed.tajweed.business.book.content.BookContent;
import io.github.omarsherifsayed.tajweed.business.book.scheduler.PrivateBookProperties;
import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the books of hadith that are not sunnah.com's (F13) from the private folder {@link PrivateBookProperties#folder()} into the
 * tables of V1_10_0: Malik's Muwatta in the narration of Yahya al-Laythi, and the Sunan of al-Darimi. No line of their text
 * is in the repository: only their counts and checksums are here.
 *
 * <p>The texts are those of the OpenITI corpus (doi.org/10.5281/zenodo.17767721, CC BY-NC-SA 4.0), from al-Maktaba al-Shamela. The
 * editors' notes and grades are left out, and each slip corrected is written inside its file
 * ({@code tajweed-docs/docs/sessions/2026-12-27-muwatta-darimi-texts.md}). A book is whole or absent, and one already there with the
 * same checksum is not read again.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HadithBookImport {

    /** What allows the texts to be used, and what was left out of them. */
    private static final String LICENCE =
            "OpenITI corpus 2025.1.9, CC BY-NC-SA 4.0; no editor's notes or grades, the ayahs from Tanzil";

    /** A Quran passage in a text. */
    private static final Pattern PASSAGE = Pattern.compile("﴿[^﴾]*﴾");

    /**
     * A book and what its file must hold.
     *
     * @param code     its code
     * @param file     its file's name in the folder
     * @param sha256   its file's SHA-256
     * @param sections its «كتاب»s
     * @param chapters its «باب»s
     * @param items    its texts
     * @param passages its Quran passages
     */
    record HadithFile(String code, String file, String sha256, int sections, int chapters, int items, int passages) {
    }

    /** The books, in the order they are shown. */
    static final List<HadithFile> BOOKS = List.of(
            new HadithFile("MUWATTA_YAHYA", "hadith-muwatta.json",
                    "71a00653d3fc85b7e89b96e50b04293800911c776740b8198c510ccd193eaaea", 61, 703, 1891, 133),
            new HadithFile("SUNAN_DARIMI", "hadith-darimi.json",
                    "b769a9ff98af5d815d8a9eabd804cd4f8d2fb4c17e6bc4ce7c113868af29427f", 24, 1374, 3546, 168));

    /** The sections of a book. */
    private static final String SECTIONS = "(select pk_id from hadith_section where book_id = ?)";

    /** The chapters of a book. */
    private static final String CHAPTERS = "(select pk_id from hadith_chapter where section_id in " + SECTIONS + ")";

    /** What a book's rows are deleted with, when its file was corrected. */
    private static final List<String> DELETES = List.of(
            "delete from hadith_quran_passage where item_id in (select pk_id from hadith_item where chapter_id in " + CHAPTERS + ")",
            "delete from hadith_item where chapter_id in " + CHAPTERS,
            "delete from hadith_chapter where section_id in " + SECTIONS,
            "delete from hadith_section where book_id = ?",
            "delete from content_source where code = (select code from hadith_book where pk_id = ?)",
            "delete from hadith_book where pk_id = ?");

    /** The folder. */
    private final PrivateBookProperties properties;

    /** Writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces a book in one transaction. */
    private final TransactionTemplate transaction;

    /**
     * Reads the books once the application has started, when a folder is named; before the topics are gathered from them.
     */
    @Order(0)
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (!properties.folder().isBlank()) {
            run(Path.of(properties.folder()), BOOKS);
        }
    }

    /**
     * Reads the books that are missing or whose file was corrected. A book that fails is left as it was and told in the
     * log; the others are read.
     *
     * @param folder the folder of the files
     * @param books  the books
     */
    void run(Path folder, List<HadithFile> books) {
        for (HadithFile b : books) {
            if (jdbc.queryForList("select sha256 from hadith_book where code = ?", String.class, b.code()).contains(b.sha256())) {
                continue;
            }
            try {
                byte[] bytes = Files.readAllBytes(folder.resolve(b.file()));
                ContentFiles.check(ContentFiles.sha256(bytes).equals(b.sha256()), "checksum of " + b.file());
                JsonNode content = JsonMapper.builder().build().readTree(bytes);
                verify(b, content, jdbc.execute((ConnectionCallback<Map<Integer, Integer>>) HadithBookImport::ayahCounts));
                transaction.executeWithoutResult(status -> replace(b, content));
                log.info("Book of hadith read: {}", b.code());
            } catch (Exception e) {
                log.error("The book of hadith {} was not read", b.code(), e);
            }
        }
    }

    /**
     * Takes a book out with all it holds; nothing happens when it is not there.
     *
     * @param code its code
     */
    void remove(String code) {
        for (int id : jdbc.queryForList("select pk_id from hadith_book where code = ?", Integer.class, code)) {
            DELETES.forEach(sql -> jdbc.update(sql, id));
        }
    }

    /**
     * How many ayahs each surah has.
     *
     * @param connection the connection
     * @return surah → its number of ayahs
     */
    private static Map<Integer, Integer> ayahCounts(Connection connection) {
        try {
            return BookContent.ayahCounts(connection);
        } catch (Exception e) {
            throw new IllegalStateException("The surahs could not be read", e);
        }
    }

    /**
     * Checks a file before anything of it is written: its counts; its sections, chapters and texts in order; exactly one
     * Quran passage for every ﴿ ﴾, its ayahs inside its surah.
     *
     * @param b         what it must hold
     * @param content   the file
     * @param ayahCount surah → its number of ayahs
     */
    private static void verify(HadithFile b, JsonNode content, Map<Integer, Integer> ayahCount) {
        JsonNode sections = content.get("books");
        JsonNode chapters = content.get("chapters");
        ContentFiles.check(b.code().equals(content.get("code").asString()), "the code of " + b.file());
        ContentFiles.check(sections.size() == b.sections() && chapters.size() == b.chapters()
                && content.get("items").size() == b.items() && content.get("quran").size() == b.passages(), "the counts of " + b);
        int last = 0;
        for (JsonNode s : sections) {
            ContentFiles.check(s.get("position").asInt() == ++last && !s.get("title").asString().isBlank(), "section " + last);
        }
        last = 0;
        int section = 0;
        for (JsonNode c : chapters) {
            int own = c.get("book").asInt();
            ContentFiles.check(c.get("position").asInt() == ++last && (own == section || own == section + 1), "chapter " + last);
            section = own;
        }
        ContentFiles.check(section == sections.size(), "a chapter in every section of " + b.file());
        Map<String, Integer> marks = new HashMap<>();
        Map<Integer, Integer> positions = new HashMap<>();
        int chapter = 0;
        for (JsonNode i : content.get("items")) {
            int own = i.get("chapter").asInt();
            int position = positions.merge(own, 1, Integer::sum);
            String text = i.get("text").asString();
            ContentFiles.check(own >= chapter && own <= chapters.size() && i.get("position").asInt() == position
                    && !text.isBlank(), "the text " + own + "/" + position);
            chapter = own;
            marks.put(own + "/" + position, Math.toIntExact(PASSAGE.matcher(text).results().count()));
        }
        Map<String, Integer> passages = new HashMap<>();
        for (JsonNode q : content.get("quran")) {
            int n = passages.merge(owner(q), 1, Integer::sum);
            Integer ayahs = ayahCount.get(q.get("surah").asInt());
            ContentFiles.check(q.get("occurrence").asInt() == n && ayahs != null && q.get("ayahTo").asInt() <= ayahs,
                    "Quran passage " + q);
        }
        marks.forEach((owner, count) -> ContentFiles.check(count.equals(passages.getOrDefault(owner, 0)),
                "a passage for every ﴿ ﴾ of " + owner));
    }

    /**
     * Whose a Quran passage is.
     *
     * @param passage the passage
     * @return {@code chapter/position}
     */
    private static String owner(JsonNode passage) {
        return passage.get("chapter").asInt() + "/" + passage.get("item").asInt();
    }

    /**
     * Writes a book in place of its earlier rows, under its earlier key.
     *
     * @param b       the book
     * @param content its file, verified
     */
    private void replace(HadithFile b, JsonNode content) {
        int id = jdbc.queryForObject("select coalesce((select pk_id from hadith_book where code = ?), "
                + "(select coalesce(max(pk_id), 0) + 1 from hadith_book))", Integer.class, b.code());
        remove(b.code());
        String title = content.get("title").asString();
        String author = content.get("author").asString();
        String source = content.get("source").asString();
        jdbc.update("insert into hadith_book (pk_id, code, title, author, narrator, edition, source_url, sha256) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?)", id, b.code(), title, author, text(content.get("narrator")),
                content.get("edition").asString(), source, b.sha256());
        List<Integer> sections = new ArrayList<>();
        for (JsonNode s : content.get("books")) {
            sections.add(jdbc.queryForObject("insert into hadith_section (book_id, position, number_in_book, title, page) "
                    + "values (?, ?, ?, ?, ?) returning pk_id", Integer.class, id, s.get("position").asInt(),
                    number(s.get("number")), s.get("title").asString(), number(s.get("page"))));
        }
        List<Integer> chapters = new ArrayList<>();
        Map<Integer, Integer> inSection = new HashMap<>();
        for (JsonNode c : content.get("chapters")) {
            int section = c.get("book").asInt();
            chapters.add(jdbc.queryForObject("insert into hadith_chapter (section_id, position, title, page) "
                    + "values (?, ?, ?, ?) returning pk_id", Integer.class, sections.get(section - 1),
                    inSection.merge(section, 1, Integer::sum), text(c.get("title")), number(c.get("page"))));
        }
        Map<String, Integer> items = new HashMap<>();
        for (JsonNode i : content.get("items")) {
            int chapter = i.get("chapter").asInt();
            int position = i.get("position").asInt();
            items.put(chapter + "/" + position, jdbc.queryForObject("insert into hadith_item (chapter_id, position, "
                    + "number_in_book, text, page) values (?, ?, ?, ?, ?) returning pk_id", Integer.class,
                    chapters.get(chapter - 1), position, text(i.get("number")), i.get("text").asString(), number(i.get("page"))));
        }
        for (JsonNode q : content.get("quran")) {
            jdbc.update("insert into hadith_quran_passage (item_id, occurrence, surah_id, ayah_from, ayah_to, word_from, word_to) "
                    + "values (?, ?, ?, ?, ?, ?, ?)", items.get(owner(q)), q.get("occurrence").asInt(), q.get("surah").asInt(),
                    q.get("ayahFrom").asInt(), q.get("ayahTo").asInt(), number(q.get("wordFrom")), number(q.get("wordTo")));
        }
        jdbc.update("insert into content_source (code, name, resource_path, sha256, licence, source_url, obtained_on) "
                + "values (?, ?, ?, ?, ?, ?, ?)", b.code(), title + " — " + author, b.file(), b.sha256(), LICENCE, source,
                Date.valueOf(LocalDate.parse(content.get("obtainedOn").asString())));
    }

    /**
     * A text that may be absent.
     *
     * @param value the value, or a JSON null
     * @return the text, or {@code null}
     */
    private static String text(JsonNode value) {
        return value.isNull() ? null : value.asString();
    }

    /**
     * A number that may be absent.
     *
     * @param value the value, or a JSON null
     * @return the number, or {@code null}
     */
    private static Integer number(JsonNode value) {
        return value.isNull() ? null : value.asInt();
    }
}
