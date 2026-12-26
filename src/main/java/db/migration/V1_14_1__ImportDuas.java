package db.migration;

import static db.migration.support.ContentFiles.check;

import db.migration.support.ContentFiles;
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
 * Imports «الدعاء من الكتاب والسنة» (F23) and «العلاج بالرقى من الكتاب والسنة» (F38) by Sa'id ibn Ali ibn Wahf al-Qahtani
 * into the tables of V1_14_0.
 *
 * <p>The texts are those of the printed editions as al-Maktaba al-Shamela holds them, page for page — nothing typed —
 * compared with the official PDF of 2025, with the scans of the original book and with an older edition; the few slips
 * corrected are written inside each file ({@code tajweed-docs/docs/plan/duas-ruqyah-plan.md}). The author's notice allows
 * his books to be printed and distributed free of charge, without deletion, addition or change.
 *
 * <p>The files were corrected later the same day; a database that imported them before is brought to them by V1_14_2.
 *
 * <p>Before a row is written: each file's SHA-256; its counts; its chapters and items in order; the book's own numbers
 * one after the other in a run; every footnote's mark exactly once in its owner's text and no mark without its footnote;
 * exactly one Quran passage for every ﴿ ﴾, its ayahs inside its surah; every count's words inside its item.
 */
public class V1_14_1__ImportDuas extends BaseJavaMigration {

    /** The two books, in the order of their keys. */
    static final List<Book> BOOKS = List.of(
            new Book("content/duas/dua-kitab-sunnah.json",
                    "fd06dd4a4813905dca94434429edb245b5563c4736209073f49d4ee489a8f9e3", 6, 215, 165, 53, 1),
            new Book("content/duas/ruqyah-kitab-sunnah.json",
                    "9b91c503ddbd41eecfd57074f033ceb167c2c56c78ad544fcec14db6957f22c4", 19, 170, 133, 29, 2));

    /** A footnote mark in a text: ⟦page:position⟧. */
    private static final Pattern MARK = Pattern.compile("⟦(\\d+):(\\d+)⟧");

    /** A Quran passage in a text. */
    private static final Pattern PASSAGE = Pattern.compile("﴿[^﴾]*﴾");

    /**
     * A content file and what it must hold.
     *
     * @param file      its path inside the application
     * @param sha256    its SHA-256 (made 2026-12-26)
     * @param chapters  its chapters
     * @param items     its items
     * @param footnotes its footnotes
     * @param passages  its Quran passages
     * @param counts    its items that are said a stated number of times
     */
    record Book(String file, String sha256, int chapters, int items, int footnotes, int passages, int counts) {
    }

    /**
     * Created by Flyway.
     */
    public V1_14_1__ImportDuas() {
        // no state
    }

    /**
     * Verifies and writes each book.
     *
     * @param context Flyway's context, giving the connection of this migration's transaction
     * @throws Exception if a file is changed or a check fails — the migration is rolled back
     */
    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        Map<Integer, Integer> ayahCount = ayahCounts(connection);
        int id = 0;
        for (Book book : BOOKS) {
            JsonNode content = JsonMapper.builder().build().readTree(ContentFiles.read(book.file(), book.sha256()));
            verify(book, content, ayahCount);
            write(connection, ++id, book, content);
        }
    }

    /**
     * How many ayahs each surah has.
     *
     * @param connection the migration's connection
     * @return surah → its number of ayahs
     * @throws Exception if the surahs cannot be read
     */
    static Map<Integer, Integer> ayahCounts(Connection connection) throws Exception {
        Map<Integer, Integer> ayahCount = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select pk_id, ayah_count from surah")) {
            while (rs.next()) {
                ayahCount.put(rs.getInt(1), rs.getInt(2));
            }
        }
        return ayahCount;
    }

    /**
     * Checks a book's content before anything of it is written.
     *
     * @param book      what it must hold
     * @param content   the file
     * @param ayahCount surah → its number of ayahs
     */
    static void verify(Book book, JsonNode content, Map<Integer, Integer> ayahCount) {
        JsonNode chapters = content.get("chapters");
        JsonNode items = content.get("items");
        JsonNode footnotes = content.get("footnotes");
        JsonNode quran = content.get("quran");
        check(chapters.size() == book.chapters() && items.size() == book.items()
                && footnotes.size() == book.footnotes() && quran.size() == book.passages(), "the counts of " + book);

        Map<String, String> texts = new HashMap<>();
        for (JsonNode c : chapters) {
            check(c.get("position").asInt() == texts.size() + 1, "the chapters in order in " + book.file());
            texts.put(c.get("position").asInt() + "/", c.get("text").isNull() ? "" : c.get("text").asString());
        }
        Map<Integer, Integer> last = new HashMap<>();
        Map<Integer, Integer> number = new HashMap<>();
        int counts = 0;
        for (JsonNode i : items) {
            int chapter = i.get("chapter").asInt();
            int position = i.get("position").asInt();
            String text = i.get("text").asString();
            check(texts.containsKey(chapter + "/") && position == last.getOrDefault(chapter, 0) + 1 && !text.isBlank(),
                    "the items in order at " + chapter + "/" + position);
            last.put(chapter, position);
            texts.put(chapter + "/" + position, text);
            if (!i.get("number").isNull()) {
                int n = i.get("number").asInt();
                // a list can be printed with its first point unnumbered: «المعنى الأول: … ٢ - والمعنى الثاني»
                check(n == 1 || n == number.getOrDefault(chapter, 1) + 1, "the book's number " + n + " in " + chapter);
                number.put(chapter, n);
            }
            if (!i.get("repeatCount").isNull()) {
                counts++;
                check(i.get("repeatCount").asInt() > 1 && text.contains(i.get("repeatText").asString()),
                        "the count of " + chapter + "/" + position + " in its own words");
            }
        }
        check(counts == book.counts(), "the stated counts of " + book.file());

        Map<String, String> markOwner = new HashMap<>();
        texts.forEach((owner, text) -> {
            Matcher m = MARK.matcher(text);
            while (m.find()) {
                String key = m.group(1) + ":" + m.group(2);
                check(markOwner.put(key, owner) == null, "mark " + key + " once, in " + owner);
            }
        });
        Set<String> seen = new HashSet<>();
        for (JsonNode f : footnotes) {
            String key = f.get("page").asInt() + ":" + f.get("position").asInt();
            check(owner(f).equals(markOwner.get(key)) && seen.add(key), "the mark of footnote " + key);
        }
        check(seen.size() == markOwner.size(), "no mark without its footnote in " + book.file());

        Map<String, Integer> passages = new HashMap<>();
        for (JsonNode q : quran) {
            int n = passages.merge(owner(q), 1, Integer::sum);
            Integer ayahs = ayahCount.get(q.get("surah").asInt());
            check(q.get("occurrence").asInt() == n && ayahs != null && q.get("ayahTo").asInt() <= ayahs,
                    "Quran passage " + q);
        }
        texts.forEach((owner, text) -> check(PASSAGE.matcher(text).results().count()
                == passages.getOrDefault(owner, 0), "a passage for every ﴿ ﴾ of " + owner));
    }

    /**
     * Who holds a footnote or a passage.
     *
     * @param entry the footnote or passage
     * @return {@code chapter/} or {@code chapter/position}
     */
    private static String owner(JsonNode entry) {
        return entry.get("chapter").asInt() + "/" + (entry.get("item").isNull() ? "" : entry.get("item").asInt());
    }

    /**
     * Writes a book with everything in it, and its row in the register of sources.
     *
     * @param connection the migration's connection
     * @param id         the book's key
     * @param book       its file and checksum
     * @param content    the file, verified
     * @throws Exception if a row cannot be written
     */
    static void write(Connection connection, int id, Book book, JsonNode content) throws Exception {
        String title = content.get("title").asString();
        String author = content.get("author").asString();
        String source = content.get("source").asString();
        try (PreparedStatement ps = connection.prepareStatement("insert into dua_book "
                + "(pk_id, code, kind, title, author, edition, source_url, sha256) values (?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, id);
            ps.setString(2, content.get("code").asString());
            ps.setString(3, content.get("kind").asString());
            ps.setString(4, title);
            ps.setString(5, author);
            ps.setString(6, content.get("edition").asString());
            ps.setString(7, source);
            ps.setString(8, book.sha256());
            ps.executeUpdate();
        }
        Map<String, Integer> owners = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement("insert into dua_chapter "
                + "(book_id, position, title, text, page) values (?, ?, ?, ?, ?) returning pk_id")) {
            for (JsonNode c : content.get("chapters")) {
                ps.setInt(1, id);
                ps.setInt(2, c.get("position").asInt());
                ps.setString(3, c.get("title").asString());
                ps.setString(4, c.get("text").isNull() ? null : c.get("text").asString());
                ps.setInt(5, c.get("page").asInt());
                owners.put(c.get("position").asInt() + "/", key(ps));
            }
        }
        try (PreparedStatement ps = connection.prepareStatement("insert into dua_item (chapter_id, position, "
                + "number_in_book, text, repeat_count, repeat_text, page) values (?, ?, ?, ?, ?, ?, ?) returning pk_id")) {
            for (JsonNode i : content.get("items")) {
                ps.setInt(1, owners.get(i.get("chapter").asInt() + "/"));
                ps.setInt(2, i.get("position").asInt());
                number(ps, 3, i.get("number"));
                ps.setString(4, i.get("text").asString());
                number(ps, 5, i.get("repeatCount"));
                ps.setString(6, i.get("repeatText").isNull() ? null : i.get("repeatText").asString());
                ps.setInt(7, i.get("page").asInt());
                owners.put(i.get("chapter").asInt() + "/" + i.get("position").asInt(), key(ps));
            }
        }
        try (PreparedStatement ps = connection.prepareStatement("insert into dua_footnote "
                + "(chapter_id, item_id, position, text, page) values (?, ?, ?, ?, ?)")) {
            for (JsonNode f : content.get("footnotes")) {
                holder(ps, f, owners);
                ps.setInt(3, f.get("position").asInt());
                ps.setString(4, f.get("text").asString());
                ps.setInt(5, f.get("page").asInt());
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = connection.prepareStatement("insert into dua_quran_passage (chapter_id, item_id, "
                + "occurrence, surah_id, ayah_from, ayah_to, word_from, word_to) values (?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (JsonNode q : content.get("quran")) {
                holder(ps, q, owners);
                ps.setInt(3, q.get("occurrence").asInt());
                ps.setInt(4, q.get("surah").asInt());
                ps.setInt(5, q.get("ayahFrom").asInt());
                ps.setInt(6, q.get("ayahTo").asInt());
                number(ps, 7, q.get("wordFrom"));
                number(ps, 8, q.get("wordTo"));
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = connection.prepareStatement("insert into content_source "
                + "(code, name, resource_path, sha256, licence, source_url, obtained_on) values (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, content.get("code").asString());
            ps.setString(2, title + " — " + author);
            ps.setString(3, book.file());
            ps.setString(4, book.sha256());
            ps.setString(5, "The author's notice: free to print and distribute, unchanged");
            ps.setString(6, source);
            ps.setDate(7, Date.valueOf(LocalDate.of(2026, 12, 26)));
            ps.executeUpdate();
        }
    }

    /**
     * Runs an insert that returns its row's key.
     *
     * @param ps the statement, its parameters set
     * @return the key
     * @throws Exception if the row cannot be written
     */
    private static int key(PreparedStatement ps) throws Exception {
        try (ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /**
     * Sets a number that may be absent.
     *
     * @param ps    the statement
     * @param index the parameter
     * @param value the number, or a JSON null
     * @throws Exception if the parameter cannot be set
     */
    private static void number(PreparedStatement ps, int index, JsonNode value) throws Exception {
        if (value.isNull()) {
            ps.setNull(index, Types.SMALLINT);
        } else {
            ps.setInt(index, value.asInt());
        }
    }

    /**
     * Sets the first two parameters: the chapter or the item that holds a footnote or a passage.
     *
     * @param ps     the statement
     * @param entry  the footnote or passage
     * @param owners who holds what → its key
     * @throws Exception if a parameter cannot be set
     */
    private static void holder(PreparedStatement ps, JsonNode entry, Map<String, Integer> owners) throws Exception {
        int id = owners.get(owner(entry));
        boolean chapter = entry.get("item").isNull();
        ps.setObject(1, chapter ? id : null, Types.INTEGER);
        ps.setObject(2, chapter ? null : id, Types.INTEGER);
    }
}
