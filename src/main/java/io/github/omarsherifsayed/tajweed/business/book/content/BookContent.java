package io.github.omarsherifsayed.tajweed.business.book.content;

import static io.github.omarsherifsayed.tajweed.general.content.ContentFiles.check;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * Checks a book of the duas, the ruqyah, the Names of Allah or the adhkar and writes it into the tables of V1_9_0 — one
 * place for the migrations and for the books whose text is not in the repository.
 *
 * <p>Before a row is written: the book's counts; its chapters and items in order; the book's own numbers one after the
 * other in a run, in the chapter or through the book; every footnote's mark exactly once in its owner's text and no mark without its footnote; exactly one
 * Quran passage for every ﴿ ﴾, its ayahs inside its surah; every count's words inside its item.
 */
public final class BookContent {

    /** What the notice printed in al-Qahtani's books allows. */
    public static final String AUTHOR_NOTICE = "The author's notice: free to print and distribute, unchanged";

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
    public record Book(String file, String sha256, int chapters, int items, int footnotes, int passages, int counts) {
    }

    /** Not instantiated. */
    private BookContent() {
    }

    /**
     * How many ayahs each surah has.
     *
     * @param connection the migration's connection
     * @return surah → its number of ayahs
     * @throws Exception if the surahs cannot be read
     */
    public static Map<Integer, Integer> ayahCounts(Connection connection) throws Exception {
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
    public static void verify(Book book, JsonNode content, Map<Integer, Integer> ayahCount) {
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
        int inBook = 0;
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
                // al-Nawawi's hadiths are numbered through the whole book, and one number is printed twice
                // the edition of «الكبائر» jumps over one number twice, 292 and 317, and no text is missing there
                // a book taken from a larger one keeps that one's numbers: al-Nasa'i's begins at 7922
                check(n == 1 || inBook == 0 || n == number.getOrDefault(chapter, 1) + 1 || n == inBook || n == inBook + 1
                                || n == inBook + 2,
                        "the book's number " + n + " in " + chapter);
                // one text can stand under two numbers: «9775/ 9776» in al-Nasa'i
                inBook = i.hasNonNull("numberTo") ? i.get("numberTo").asInt() : n;
                check(inBook >= n, "the last number of " + n);
                number.put(chapter, inBook);
            } else if (i.hasNonNull("numberTo")) {
                // a text whose number the copies of the edition do not agree on: none is stored, and the count goes on
                check(i.get("numberTo").asInt() == inBook + 1, "the place of the text without a number at " + chapter + "/" + position);
                inBook++;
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
     * @param licence    what allows its text to be used, as the register of sources says it
     * @throws Exception if a row cannot be written
     */
    public static void write(Connection connection, int id, Book book, JsonNode content, String licence)
            throws Exception {
        String title = content.get("title").asString();
        String author = content.get("author").asString();
        String source = content.get("source").asString();
        try (PreparedStatement ps = connection.prepareStatement("insert into book "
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
        try (PreparedStatement ps = connection.prepareStatement("insert into book_chapter "
                + "(book_id, position, title, text, page) values (?, ?, ?, ?, ?) returning pk_id")) {
            for (JsonNode c : content.get("chapters")) {
                ps.setInt(1, id);
                ps.setInt(2, c.get("position").asInt());
                ps.setString(3, c.get("title").asString());
                ps.setString(4, c.get("text").isNull() ? null : c.get("text").asString());
                number(ps, 5, c.get("page"));
                owners.put(c.get("position").asInt() + "/", key(ps));
            }
        }
        try (PreparedStatement ps = connection.prepareStatement("insert into book_item (chapter_id, position, "
                + "number_in_book, text, repeat_count, repeat_text, page) values (?, ?, ?, ?, ?, ?, ?) returning pk_id")) {
            for (JsonNode i : content.get("items")) {
                ps.setInt(1, owners.get(i.get("chapter").asInt() + "/"));
                ps.setInt(2, i.get("position").asInt());
                number(ps, 3, i.get("number"));
                ps.setString(4, i.get("text").asString());
                number(ps, 5, i.get("repeatCount"));
                ps.setString(6, i.get("repeatText").isNull() ? null : i.get("repeatText").asString());
                number(ps, 7, i.get("page"));
                owners.put(i.get("chapter").asInt() + "/" + i.get("position").asInt(), key(ps));
            }
        }
        try (PreparedStatement ps = connection.prepareStatement("insert into book_footnote "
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
        try (PreparedStatement ps = connection.prepareStatement("insert into book_quran_passage (chapter_id, item_id, "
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
            ps.setString(5, licence);
            ps.setString(6, source);
            ps.setDate(7, Date.valueOf(content.hasNonNull("obtainedOn")
                    ? LocalDate.parse(content.get("obtainedOn").asString()) : LocalDate.of(2026, 12, 26)));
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

    /**
     * Writes the parts a book's chapters stand in (since V1_9_0), for a book that has them.
     *
     * @param connection the connection
     * @param id         the book's key
     * @param content    the file, verified, its chapters written
     * @throws Exception if a chapter is missing
     */
    public static void writeParts(Connection connection, int id, JsonNode content) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement(
                "update book_chapter set part = ? where book_id = ? and position = ?")) {
            for (JsonNode c : content.get("chapters")) {
                if (c.hasNonNull("part")) {
                    ps.setString(1, c.get("part").asString());
                    ps.setInt(2, id);
                    ps.setInt(3, c.get("position").asInt());
                    check(ps.executeUpdate() == 1, "the part of chapter " + c.get("position").asInt());
                }
            }
        }
    }

    /**
     * Checks a book's Names: numbered from 1 without a gap, each in the title of the entry that explains it.
     *
     * @param content the file
     * @param count   how many Names it explains
     */
    public static void verifyNames(JsonNode content, int count) {
        JsonNode names = content.get("names");
        check(names.size() == count, "the count of the Names");
        int last = 0;
        for (JsonNode n : names) {
            String title = content.get("chapters").get(n.get("chapter").asInt() - 1).get("title").asString();
            check(n.get("number").asInt() == ++last && title.contains(n.get("name").asString()),
                    "Name " + last + " in the title of its entry");
        }
    }

    /**
     * Writes a book's Names, each at its entry.
     *
     * @param connection the migration's connection
     * @param id         the book's key
     * @param content    the file, verified
     * @throws Exception if a Name's entry is missing
     */
    public static void writeNames(Connection connection, int id, JsonNode content) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement("insert into book_name_of_allah (book_id, chapter_id, number, name) "
                + "select c.book_id, c.pk_id, ?, ? from book_chapter c where c.book_id = ? and c.position = ?")) {
            for (JsonNode n : content.get("names")) {
                ps.setInt(1, n.get("number").asInt());
                ps.setString(2, n.get("name").asString());
                ps.setInt(3, id);
                ps.setInt(4, n.get("chapter").asInt());
                check(ps.executeUpdate() == 1, "the entry of Name " + n.get("number").asInt());
            }
        }
    }
}
