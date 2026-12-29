package io.github.omarsherifsayed.tajweed.business.adhkar.search;

import io.github.omarsherifsayed.tajweed.business.hadith.search.HadithWords;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The texts of the books of adhkar, duas, ruqyah, virtues and the Names in memory, tidied for the search by the rules of the
 * hadiths ({@link HadithWords}): «حصن المسلم», then each {@code dua_book} (about 3 MB in all). A search stays in the books of
 * one kind. Read at the first search, and again when a book was added or corrected.
 */
@Component
@RequiredArgsConstructor
public class AdhkarSearchIndex {

    /** The code of «حصن المسلم», whose tables are its own. */
    public static final String HISN = "HISN_ALMUSLIM";

    /** The kind of «حصن المسلم» and of the books beside it. */
    public static final String ADHKAR = "ADHKAR";

    /** A footnote's mark: its page and place are not words of the text. */
    private static final Pattern MARK = Pattern.compile("⟦[^⟧]*⟧");

    /** The texts, in the books' order, a chapter's own text before its items; headings are no texts: book, kind, row, whether it is a chapter's own, chapter, its title, number, page, text. */
    private static final String TEXTS = "select * from (select '" + HISN + "' as code, '" + ADHKAR
            + "' as kind, 0 as book, i.pk_id, false as own, i.chapter_id as chapter, "
            + "c.title, i.pk_id as number, i.page, i.text, i.pk_id as place from hisn_item i join hisn_chapter c on c.pk_id = i.chapter_id "
            + "union all select b.code, b.kind, b.pk_id, i.pk_id, false, c.position, c.title, i.number_in_book, i.page, i.text, i.position "
            + "from dua_item i join dua_chapter c on c.pk_id = i.chapter_id join dua_book b on b.pk_id = c.book_id "
            + "where i.text not like '§ %' "
            + "union all select b.code, b.kind, b.pk_id, c.pk_id, true, c.position, c.title, null, c.page, c.text, 0 "
            + "from dua_chapter c join dua_book b on b.pk_id = c.book_id where c.text is not null) t order by book, chapter, place";

    /** The database. */
    private final JdbcTemplate jdbc;

    /** What is searched now, or {@code null} before the first search. */
    private volatile Snapshot snapshot;

    /**
     * A text of a book.
     *
     * @param book    the book's code
     * @param id      its row: an item, or a chapter
     * @param own     whether it is the chapter's own text and not an item's
     * @param chapter its chapter's place in the book
     * @param title   its chapter's title
     * @param number  the book's own number, or {@code null}
     * @param page    its page, or {@code null}
     */
    public record Hit(String book, int id, boolean own, int chapter, String title, Integer number, Integer page) {
    }

    /**
     * What a search found.
     *
     * @param hits   the texts of the page
     * @param total  how many were found in the book chosen, or in all
     * @param counts book → how many were found in it, whatever book was chosen
     */
    public record Found(List<Hit> hits, int total, Map<String, Integer> counts) {
    }

    /**
     * A text as it is searched.
     *
     * @param kind  its book's kind
     * @param hit   whose it is
     * @param plain its words, tidied
     */
    private record Entry(String kind, Hit hit, String plain) {
    }

    /**
     * One reading of the database.
     *
     * @param books   the books it holds, with their checksums
     * @param entries the texts
     */
    private record Snapshot(String books, List<Entry> entries) {
    }

    /**
     * Searches the texts.
     *
     * @param query words, with or without tashkeel
     * @param kind  the kind of the books searched in, or {@code null} for every book
     * @param book  the code of the book searched in, or {@code null} for all of them
     * @param page  the page, from 0
     * @param size  the page's size
     * @return what was found
     */
    public Found search(String query, String kind, String book, int page, int size) {
        List<String> words = HadithWords.words(query);
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (words.isEmpty()) {
            return new Found(List.of(), 0, counts);
        }
        List<Hit> together = new ArrayList<>();
        List<Hit> others = new ArrayList<>();
        for (Entry e : current().entries()) {
            int match = kind == null || kind.equals(e.kind()) ? HadithWords.match(e.plain(), words) : HadithWords.NONE;
            if (match != HadithWords.NONE) {
                counts.merge(e.hit().book(), 1, Integer::sum);
                if (book == null || book.equals(e.hit().book())) {
                    (match == HadithWords.TOGETHER ? together : others).add(e.hit());
                }
            }
        }
        together.addAll(others);
        return new Found(together.stream().skip((long) page * size).limit(size).toList(), together.size(), counts);
    }

    /**
     * What is searched now: read again when the books are not those it was read from.
     *
     * @return the texts
     */
    private Snapshot current() {
        String books = jdbc.queryForObject("select coalesce(string_agg(code || sha256, ' ' order by pk_id), '') from dua_book",
                String.class);
        Snapshot now = snapshot;
        if (now == null || !now.books().equals(books)) {
            now = new Snapshot(books, jdbc.query(TEXTS, (rs, n) -> new Entry(rs.getString("kind"),
                    new Hit(rs.getString("code"), rs.getInt("pk_id"), rs.getBoolean("own"), rs.getInt("chapter"), rs.getString("title"),
                            rs.getObject("number", Integer.class), rs.getObject("page", Integer.class)),
                    HadithWords.plain(MARK.matcher(rs.getString("text")).replaceAll(" ")))));
            snapshot = now;
        }
        return now;
    }
}
