package db.migration;

import static db.migration.support.ContentFiles.check;

import db.migration.V1_14_1__ImportDuas.Book;
import db.migration.support.ContentFiles;
import java.sql.Connection;
import java.sql.PreparedStatement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Imports «شرح أسماء الله الحسنى في ضوء الكتاب والسنة» (F39) by Sa'id ibn Ali ibn Wahf al-Qahtani into the tables of V1_14_0
 * and V1_15_0.
 *
 * <p>The text is that of the printed edition as al-Maktaba al-Shamela holds it — nothing typed — compared with the author's
 * own abridgement and, letter by letter, with the PDF of his official site; the few slips corrected are written inside the
 * file ({@code tajweed-docs/docs/plan/names-of-allah-plan.md}). It is checked and written as the duas are, then the 99
 * Names, each at the entry whose title holds it.
 */
public class V1_15_1__ImportNames extends BaseJavaMigration {

    /** The book and what it must hold. */
    static final Book BOOK = new Book("content/duas/names-sharh.json",
            "a26266a27b9bc1261887646545d3205afcfb3d0bb9a7f707b33390e6c3c17bf4", 83, 564, 592, 373, 0);

    /** Its key, after the duas and the ruqyah. */
    private static final int ID = 3;

    /** How many Names it explains. */
    private static final int NAMES = 99;

    /**
     * Created by Flyway.
     */
    public V1_15_1__ImportNames() {
        // no state
    }

    /**
     * Verifies and writes the book, then its Names.
     *
     * @param context Flyway's context, giving the connection of this migration's transaction
     * @throws Exception if the file is changed or a check fails — the migration is rolled back
     */
    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        JsonNode content = JsonMapper.builder().build().readTree(ContentFiles.read(BOOK.file(), BOOK.sha256()));
        V1_14_1__ImportDuas.verify(BOOK, content, V1_14_1__ImportDuas.ayahCounts(connection));
        JsonNode names = content.get("names");
        check(names.size() == NAMES, "the count of the Names");
        int last = 0;
        for (JsonNode n : names) {
            String title = content.get("chapters").get(n.get("chapter").asInt() - 1).get("title").asString();
            check(n.get("number").asInt() == ++last && title.contains(n.get("name").asString()),
                    "Name " + last + " in the title of its entry");
        }
        V1_14_1__ImportDuas.write(connection, ID, BOOK, content);
        try (PreparedStatement ps = connection.prepareStatement("insert into dua_name (book_id, chapter_id, number, name) "
                + "select c.book_id, c.pk_id, ?, ? from dua_chapter c where c.book_id = ? and c.position = ?")) {
            for (JsonNode n : names) {
                ps.setInt(1, n.get("number").asInt());
                ps.setString(2, n.get("name").asString());
                ps.setInt(3, ID);
                ps.setInt(4, n.get("chapter").asInt());
                check(ps.executeUpdate() == 1, "the entry of Name " + n.get("number").asInt());
            }
        }
    }
}
