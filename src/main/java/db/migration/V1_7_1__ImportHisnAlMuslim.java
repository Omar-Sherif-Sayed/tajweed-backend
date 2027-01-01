package db.migration;

import static io.github.omarsherifsayed.tajweed.general.content.ContentFiles.check;

import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Imports «حصن المسلم من أذكار الكتاب والسنة» by Sa'id ibn Ali ibn Wahf al-Qahtani (F12, and its virtues for F29) into
 * the tables of V1_7_0.
 *
 * <p>The text is the official PDF of the author's site (binwahaf.com/ar/book/854/, 2025-12 edition), rebuilt from the
 * names its fonts give every glyph — nothing typed — and compared with sunnah.com's copy (the author's decision of
 * 2026-12-07: the book's own tashkeel; {@code tajweed-docs/docs/plan/adhkar-hisn-plan.md}). The book's notice allows
 * it to be printed and distributed free of charge, without deletion, addition or change. The repeat counts come from a
 * reviewed list, each with the book's own words for it.
 *
 * <p>Before a row is written: both files' SHA-256; the counts (134 parts, 267 adhkar, 314 footnotes, 27 Quran
 * passages, 52 virtues, 22 counts); every footnote's mark exactly once in its owner's text and no mark without its
 * footnote; every Quran passage's ﴿ ﴾ present in its owner's text and its ayahs in the {@code ayah} table; every count's
 * words inside its dhikr.
 */
public class V1_7_1__ImportHisnAlMuslim extends BaseJavaMigration {

    /** The book's text, chapters, footnotes, Quran passages and virtues. */
    static final String BOOK_FILE = "content/hisn-almuslim/hisn-almuslim.json";

    /** Its SHA-256 (made 2026-12-08). */
    static final String BOOK_SHA256 = "9d9f336ca6450414b4a46e3c84b678ee4ae99b00c5a2e14764c3b74cb9c72901";

    /** The reviewed repeat counts. */
    static final String COUNTS_FILE = "content/reviewed/hisn-repeat-counts.csv";

    /** Its SHA-256 (reviewed 2026-12-08). */
    static final String COUNTS_SHA256 = "c56d6509f365e3e9296c1b684b66eb575d408895165a90c5117d5750d7d1b83b";

    /** A footnote mark in a text: ⟦page:marker⟧. */
    private static final Pattern MARK = Pattern.compile("⟦(\\d+):(\\d+)⟧");

    /** A Quran passage in a text. */
    private static final Pattern PASSAGE = Pattern.compile("﴿[^﴾]*﴾");

    /**
     * Created by Flyway.
     */
    public V1_7_1__ImportHisnAlMuslim() {
        // no state
    }

    /**
     * Verifies everything, then writes the rows.
     *
     * @param context Flyway's context, giving the connection of this migration's transaction
     * @throws Exception if a file is changed or a check fails — the migration is rolled back
     */
    @Override
    public void migrate(Context context) throws Exception {
        JsonNode book = JsonMapper.builder().build().readTree(ContentFiles.read(BOOK_FILE, BOOK_SHA256));
        List<String[]> counts = ContentFiles.csv(ContentFiles.text(COUNTS_FILE, COUNTS_SHA256), 3);
        JsonNode chapters = book.get("chapters");
        JsonNode items = book.get("items");
        JsonNode footnotes = book.get("footnotes");
        JsonNode quran = book.get("quran");
        JsonNode virtues = book.get("virtues");
        check(chapters.size() == 134 && items.size() == 267 && footnotes.size() == 314 && quran.size() == 27
                && virtues.size() == 52 && counts.size() == 22, "the counts 134 / 267 / 314 / 27 / 52 / 22");

        Map<Integer, String> chapterText = new HashMap<>();
        for (JsonNode c : chapters) {
            int n = c.get("number").asInt();
            check(n == chapterText.size() - 1, "the parts in order -1 … 132 at " + n);
            chapterText.put(n, c.get("text").isNull() ? "" : c.get("text").asString());
        }
        Map<Integer, String> itemText = new HashMap<>();
        for (JsonNode i : items) {
            int n = i.get("number").asInt();
            check(n == itemText.size() + 1 && chapterText.containsKey(i.get("chapter").asInt()),
                    "the adhkar in order, each in a part, at " + n);
            itemText.put(n, i.get("text").asString());
        }
        Map<Integer, String[]> repeat = new HashMap<>();
        for (String[] r : counts) {
            int n = Integer.parseInt(r[0]);
            check(itemText.containsKey(n) && itemText.get(n).contains(r[2]) && Integer.parseInt(r[1]) > 1
                    && repeat.put(n, r) == null, "the count of dhikr " + n + " in its own words");
        }

        // Every mark of every text, and every footnote under its owner.
        Map<String, String> markOwner = new HashMap<>();
        chapterText.forEach((n, t) -> marks(t, "chapter " + n, markOwner));
        itemText.forEach((n, t) -> marks(t, "item " + n, markOwner));
        Set<String> seen = new HashSet<>();
        for (JsonNode f : footnotes) {
            String key = f.get("page").asInt() + ":" + f.get("marker").asInt();
            String owner = f.get("item").isNull() ? "chapter " + f.get("chapter").asInt()
                    : "item " + f.get("item").asInt();
            check(f.get("item").isNull() != f.get("chapter").isNull(), "one owner for footnote " + key);
            check(owner.equals(markOwner.get(key)) && seen.add(key), "the mark of footnote " + key + " in " + owner);
        }
        check(seen.size() == markOwner.size(), "no mark without its footnote");

        Connection connection = context.getConnection();
        Map<Integer, Integer> ayahCount = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select pk_id, ayah_count from surah")) {
            while (rs.next()) {
                ayahCount.put(rs.getInt(1), rs.getInt(2));
            }
        }
        for (JsonNode q : quran) {
            String owner = q.get("item").isNull() ? chapterText.get(q.get("chapter").asInt())
                    : itemText.get(q.get("item").asInt());
            Matcher m = PASSAGE.matcher(owner);
            int found = 0;
            while (m.find()) {
                found++;
            }
            Integer last = ayahCount.get(q.get("surah").asInt());
            check(q.get("occurrence").asInt() <= found && last != null && q.get("ayahTo").asInt() <= last,
                    "Quran passage " + q);
        }

        insertChapters(connection, chapters);
        insertItems(connection, items, repeat);
        Map<String, Integer> footnoteId = insertFootnotes(connection, footnotes);
        insertQuran(connection, quran);
        insertVirtues(connection, virtues, footnoteId);
        try (PreparedStatement ps = connection.prepareStatement("insert into content_source "
                + "(code, name, resource_path, sha256, licence, source_url, obtained_on) values (?, ?, ?, ?, ?, ?, ?)")) {
            source(ps, "HISN_ALMUSLIM", "حصن المسلم من أذكار الكتاب والسنة — سعيد بن علي بن وهف القحطاني", BOOK_FILE,
                    BOOK_SHA256, "The author's notice: free to print and distribute, unchanged",
                    book.get("source").asString(), LocalDate.of(2026, 12, 8));
            source(ps, "HISN_ALMUSLIM_COUNTS", "Hisn al-Muslim — repeat counts (reviewed list)", COUNTS_FILE,
                    COUNTS_SHA256, "Our own list, quoting the book", book.get("source").asString(),
                    LocalDate.of(2026, 12, 8));
            ps.executeBatch();
        }
    }

    /**
     * Records the marks of a text, each with its owner; a mark found twice stops the import.
     *
     * @param text  the text
     * @param owner who holds it, e.g. {@code item 12}
     * @param into  mark ({@code page:marker}) → owner
     */
    private static void marks(String text, String owner, Map<String, String> into) {
        Matcher m = MARK.matcher(text);
        while (m.find()) {
            String key = m.group(1) + ":" + m.group(2);
            check(into.put(key, owner) == null, "mark " + key + " once, in " + owner);
        }
    }

    /**
     * Writes the parts of the book.
     *
     * @param connection the migration's connection
     * @param chapters   the parts
     * @throws Exception if a row cannot be written
     */
    private static void insertChapters(Connection connection, JsonNode chapters) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement(
                "insert into hisn_chapter (pk_id, title, page, text) values (?, ?, ?, ?)")) {
            for (JsonNode c : chapters) {
                ps.setInt(1, c.get("number").asInt());
                ps.setString(2, c.get("title").asString());
                ps.setInt(3, c.get("page").asInt());
                ps.setString(4, c.get("text").isNull() ? null : c.get("text").asString());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Writes the adhkar with their counts.
     *
     * @param connection the migration's connection
     * @param items      the adhkar
     * @param repeat     dhikr → its row of the reviewed counts
     * @throws Exception if a row cannot be written
     */
    private static void insertItems(Connection connection, JsonNode items, Map<Integer, String[]> repeat)
            throws Exception {
        try (PreparedStatement ps = connection.prepareStatement("insert into hisn_item (pk_id, chapter_id, "
                + "number_in_chapter, page, text, repeat_count, repeat_text, sunnah_hadith_number) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (JsonNode i : items) {
                int n = i.get("number").asInt();
                String[] r = repeat.get(n);
                ps.setInt(1, n);
                ps.setInt(2, i.get("chapter").asInt());
                if (i.get("inChapter").isNull()) {
                    ps.setNull(3, Types.SMALLINT);
                } else {
                    ps.setInt(3, i.get("inChapter").asInt());
                }
                ps.setInt(4, i.get("page").asInt());
                ps.setString(5, i.get("text").asString());
                if (r == null) {
                    ps.setNull(6, Types.SMALLINT);
                    ps.setNull(7, Types.VARCHAR);
                } else {
                    ps.setInt(6, Integer.parseInt(r[1]));
                    ps.setString(7, r[2]);
                }
                ps.setString(8, i.get("sunnah").isNull() ? null : i.get("sunnah").asString());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Writes the footnotes.
     *
     * @param connection the migration's connection
     * @param footnotes  the footnotes
     * @return {@code page:marker} → the footnote's key
     * @throws Exception if a row cannot be written
     */
    private static Map<String, Integer> insertFootnotes(Connection connection, JsonNode footnotes) throws Exception {
        Map<String, Integer> ids = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement("insert into hisn_footnote "
                + "(chapter_id, item_id, page, marker, text) values (?, ?, ?, ?, ?) returning pk_id")) {
            for (JsonNode f : footnotes) {
                owner(ps, f);
                ps.setInt(3, f.get("page").asInt());
                ps.setInt(4, f.get("marker").asInt());
                ps.setString(5, f.get("text").asString());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    ids.put(f.get("page").asInt() + ":" + f.get("marker").asInt(), rs.getInt(1));
                }
            }
        }
        return ids;
    }

    /**
     * Writes the Quran passages.
     *
     * @param connection the migration's connection
     * @param quran      the passages
     * @throws Exception if a row cannot be written
     */
    private static void insertQuran(Connection connection, JsonNode quran) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement("insert into hisn_quran_passage (chapter_id, item_id, "
                + "occurrence, surah_id, ayah_from, ayah_to, word_from, word_to) values (?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (JsonNode q : quran) {
                owner(ps, q);
                ps.setInt(3, q.get("occurrence").asInt());
                ps.setInt(4, q.get("surah").asInt());
                ps.setInt(5, q.get("ayahFrom").asInt());
                ps.setInt(6, q.get("ayahTo").asInt());
                for (int k = 0; k < 2; k++) {
                    JsonNode w = q.get(k == 0 ? "wordFrom" : "wordTo");
                    if (w.isNull()) {
                        ps.setNull(7 + k, Types.SMALLINT);
                    } else {
                        ps.setInt(7 + k, w.asInt());
                    }
                }
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Writes the virtues, in order.
     *
     * @param connection the migration's connection
     * @param virtues    the virtues
     * @param footnoteId {@code page:marker} → footnote key
     * @throws Exception if a row cannot be written
     */
    private static void insertVirtues(Connection connection, JsonNode virtues, Map<String, Integer> footnoteId)
            throws Exception {
        try (PreparedStatement ps = connection.prepareStatement(
                "insert into hisn_virtue (position, kind, item_id, footnote_id) values (?, ?, ?, ?)")) {
            for (JsonNode v : virtues) {
                ps.setInt(1, v.get("position").asInt());
                ps.setString(2, v.get("kind").asString());
                if (v.get("item").isNull()) {
                    JsonNode f = v.get("footnote");
                    Integer id = footnoteId.get(f.get("page").asInt() + ":" + f.get("marker").asInt());
                    check(id != null, "the footnote of virtue " + v.get("position").asInt());
                    ps.setNull(3, Types.SMALLINT);
                    ps.setInt(4, id);
                } else {
                    ps.setInt(3, v.get("item").asInt());
                    ps.setNull(4, Types.INTEGER);
                }
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Sets the first two parameters, the chapter or the dhikr that holds a footnote or a passage.
     *
     * @param ps    the statement
     * @param entry the footnote or passage
     * @throws Exception if a parameter cannot be set
     */
    private static void owner(PreparedStatement ps, JsonNode entry) throws Exception {
        if (entry.get("item").isNull()) {
            ps.setInt(1, entry.get("chapter").asInt());
            ps.setNull(2, Types.SMALLINT);
        } else {
            ps.setNull(1, Types.SMALLINT);
            ps.setInt(2, entry.get("item").asInt());
        }
    }

    /**
     * Adds one row of the register of content sources to the batch.
     *
     * @param ps       the statement
     * @param code     its code
     * @param name     its name
     * @param path     the file
     * @param sha256   the file's checksum
     * @param licence  its terms, short
     * @param url      where it comes from
     * @param obtained the day it was made
     * @throws Exception if a parameter cannot be set
     */
    private static void source(PreparedStatement ps, String code, String name, String path, String sha256,
            String licence, String url, LocalDate obtained) throws Exception {
        ps.setString(1, code);
        ps.setString(2, name);
        ps.setString(3, path);
        ps.setString(4, sha256);
        ps.setString(5, licence);
        ps.setString(6, url);
        ps.setDate(7, Date.valueOf(obtained));
        ps.addBatch();
    }
}
