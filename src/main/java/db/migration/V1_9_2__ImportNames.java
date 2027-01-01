package db.migration;

import io.github.omarsherifsayed.tajweed.business.book.content.BookContent;
import io.github.omarsherifsayed.tajweed.business.book.content.BookContent.Book;
import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.sql.Connection;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Imports «شرح أسماء الله الحسنى في ضوء الكتاب والسنة» (F39) by Sa'id ibn Ali ibn Wahf al-Qahtani into the tables of V1_1_0.
 *
 * <p>The text is that of the printed edition as al-Maktaba al-Shamela holds it — nothing typed — compared with the author's
 * own abridgement and, letter by letter, with the PDF of his official site; the few slips corrected are written inside the
 * file ({@code tajweed-docs/docs/plan/names-of-allah-plan.md}). It is checked and written as the duas are, then the 99
 * Names, each at the entry whose title holds it.
 */
public class V1_9_2__ImportNames extends BaseJavaMigration {

    /** The book and what it must hold. */
    static final Book BOOK = new Book("content/books/names-sharh.json",
            "a26266a27b9bc1261887646545d3205afcfb3d0bb9a7f707b33390e6c3c17bf4", 83, 564, 592, 373, 0);

    /** Its key, after the duas and the ruqyah. */
    private static final int ID = 3;

    /** How many Names it explains. */
    private static final int NAMES = 99;

    /**
     * Created by Flyway.
     */
    public V1_9_2__ImportNames() {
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
        BookContent.verify(BOOK, content, BookContent.ayahCounts(connection));
        BookContent.verifyNames(content, NAMES);
        BookContent.write(connection, ID, BOOK, content, BookContent.AUTHOR_NOTICE);
        BookContent.writeNames(connection, ID, content);
    }
}
