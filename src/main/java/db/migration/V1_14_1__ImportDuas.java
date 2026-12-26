package db.migration;

import db.migration.support.ContentFiles;
import db.migration.support.DuaBooks;
import db.migration.support.DuaBooks.Book;
import java.sql.Connection;
import java.util.List;
import java.util.Map;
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
        Map<Integer, Integer> ayahCount = DuaBooks.ayahCounts(connection);
        int id = 0;
        for (Book book : BOOKS) {
            JsonNode content = JsonMapper.builder().build().readTree(ContentFiles.read(book.file(), book.sha256()));
            DuaBooks.verify(book, content, ayahCount);
            DuaBooks.write(connection, ++id, book, content, DuaBooks.AUTHOR_NOTICE);
        }
    }
}
