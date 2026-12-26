package db.migration;

import static db.migration.support.ContentFiles.check;

import db.migration.V1_14_1__ImportDuas.Book;
import db.migration.support.ContentFiles;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Types;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Brings the duas (F23) and the ruqyah (F38) of a database that imported them before the corrections of 2026-12-26 to
 * the corrected files: one word of dua 127 («الْكَفَرَةَ», as in Musnad Ahmad, al-Adab al-Mufrad, the original book and the
 * edition of 2025) and slips of the vowel marks. Every correction is written, with its reason, inside its file.
 *
 * <p>Only texts change: the chapters, the items, the footnotes and the Quran passages stay the same in number and order.
 * On a new database V1_14_1 has already written the corrected files, and nothing changes here.
 */
public class V1_14_2__CorrectDuas extends BaseJavaMigration {

    /** Finds a chapter's text by its book and position; the third key is not used. */
    private static final String CHAPTER = "dua_chapter t where t.book_id = ? and t.position = ? and ?::int is null";

    /** Finds an item's text by its book, its chapter's position and its own. */
    private static final String ITEM = "dua_item t where t.chapter_id = (select pk_id from dua_chapter "
            + "where book_id = ? and position = ?) and t.position = ?";

    /** Finds a footnote's text by its book, its page and its number on the page. */
    private static final String FOOTNOTE = "dua_footnote t where coalesce(t.chapter_id, (select i.chapter_id "
            + "from dua_item i where i.pk_id = t.item_id)) in (select pk_id from dua_chapter where book_id = ?) "
            + "and t.page = ? and t.position = ?";

    /**
     * Created by Flyway.
     */
    public V1_14_2__CorrectDuas() {
        // no state
    }

    /**
     * Writes each text that differs from its file, then the files' checksums.
     *
     * @param context Flyway's context, giving the connection of this migration's transaction
     * @throws Exception if a file is changed or a text has no row — the migration is rolled back
     */
    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        int id = 0;
        for (Book book : V1_14_1__ImportDuas.BOOKS) {
            id++;
            JsonNode content = JsonMapper.builder().build().readTree(ContentFiles.read(book.file(), book.sha256()));
            for (JsonNode c : content.get("chapters")) {
                correct(connection, CHAPTER, id, c.get("position").asInt(), null, c.get("text"));
            }
            for (JsonNode i : content.get("items")) {
                correct(connection, ITEM, id, i.get("chapter").asInt(), i.get("position").asInt(), i.get("text"));
            }
            for (JsonNode f : content.get("footnotes")) {
                correct(connection, FOOTNOTE, id, f.get("page").asInt(), f.get("position").asInt(), f.get("text"));
            }
            sign(connection, "update dua_book set sha256 = ?, updated_at = now() where code = ? and sha256 <> ?",
                    book, content);
            sign(connection, "update content_source set sha256 = ? where code = ? and sha256 <> ?", book, content);
        }
    }

    /**
     * Writes one text where it differs from the file.
     *
     * @param connection the migration's connection
     * @param where      the table and how the row is found
     * @param book       the book's key
     * @param first      the second key
     * @param second     the third key, or null
     * @param text       the text of the file
     * @throws Exception if there is not exactly one such row
     */
    private static void correct(Connection connection, String where, int book, int first, Integer second, JsonNode text)
            throws Exception {
        String value = text.isNull() ? null : text.asString();
        int key;
        String stored;
        try (PreparedStatement ps = connection.prepareStatement("select t.pk_id, t.text from " + where)) {
            ps.setInt(1, book);
            ps.setInt(2, first);
            ps.setObject(3, second, Types.INTEGER);
            try (ResultSet rs = ps.executeQuery()) {
                check(rs.next(), "a row at " + book + "/" + first + "/" + second);
                key = rs.getInt(1);
                stored = rs.getString(2);
                check(!rs.next(), "one row at " + book + "/" + first + "/" + second);
            }
        }
        if (value != null && !value.equals(stored)) {
            try (PreparedStatement ps = connection.prepareStatement("update " + where.substring(0, where.indexOf(' '))
                    + " set text = ?, updated_at = now() where pk_id = ?")) {
                ps.setString(1, value);
                ps.setInt(2, key);
                ps.executeUpdate();
            }
        }
    }

    /**
     * Writes a file's checksum where the old one stands.
     *
     * @param connection the migration's connection
     * @param sql        the update: the checksum, the book's code, the checksum
     * @param book       the file and its checksum
     * @param content    the file
     * @throws Exception if the row cannot be written
     */
    private static void sign(Connection connection, String sql, Book book, JsonNode content) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, book.sha256());
            ps.setString(2, content.get("code").asString());
            ps.setString(3, book.sha256());
            ps.executeUpdate();
        }
    }
}
