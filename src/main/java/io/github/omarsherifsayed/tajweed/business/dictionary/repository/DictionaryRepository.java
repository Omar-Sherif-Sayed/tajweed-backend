package io.github.omarsherifsayed.tajweed.business.dictionary.repository;

import io.github.omarsherifsayed.tajweed.business.dictionary.enums.DictionaryCategory;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionary;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryCount;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryLink;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryRoot;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the books of the dictionary and finds their entries.
 */
@Repository
@RequiredArgsConstructor
public class DictionaryRepository {

    /** An entry's roots, joined by commas. */
    private static final String ROOTS = "(select string_agg(r.root, ',' order by r.root) from dictionary_entry_root r "
            + "where r.entry_id = e.pk_id)";

    /**
     * Follows {@code found}: of the entries with the word in their text, those of the roots it may come from
     * ({@link DictionaryWords#likelyRoots}). The root with the most such entries is first, and
     * of two with as many, the one whose entries have it more often. Then the page itself, chosen by its order alone, so
     * that the texts of the other entries are not read; of the titles, one that is the word alone is before a longer one.
     */
    private static final String LIKELY = ", rooted as materialized (select entry_id, root from dictionary_entry_root "
            + "where root = any(string_to_array(?, ','))), "
            + "counted as (select r.root, count(*) as entries, array_agg(f.id) as ids from rooted r "
            + "join found f on f.id = r.entry_id where f.place = 2 group by r.root), "
            + "tied as (select c.*, count(*) over (partition by entries) > 1 as tie from counted c), "
            + "likely as (select root, row_number() over (order by entries desc, case when tie then (select sum((select "
            + "cardinality(w.positions) from unnest(e.search_vector) w where w.lexeme = ?)) from dictionary_entry e "
            + "where e.pk_id = any(ids)) end desc, root) as rank from tied), "
            + "raised as (select r.entry_id as id, min(k.rank) as rank from likely k "
            + "join dictionary_entry_root r on r.root = k.root where k.rank <= ? group by r.entry_id), "
            + "shown as (select f.id, f.place, case when f.place = 1 then (select position(' ' in trim(t.head)) > 0 "
            + "from dictionary_entry t where t.pk_id = f.id) end as longer, a.rank, d.code, d.position as book, e.position "
            + "from found f "
            + "join dictionary_entry e on e.pk_id = f.id join dictionary d on d.pk_id = e.dictionary_id "
            + "left join raised a on a.id = f.id and f.place = 2 where ? or d.code = any(string_to_array(?, ',')) "
            + "order by f.place, longer, a.rank nulls last, d.position, e.position limit ? offset ?) ";

    /** An entry to go to. */
    private static final String LINK = "select d.code, e.source_number, e.head from dictionary_entry e "
            + "join dictionary d on d.pk_id = e.dictionary_id ";

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The books.
     *
     * @return the books, in order
     */
    public List<DtoDictionary> books() {
        return jdbc.query("select d.* from dictionary d order by d.position", (rs, n) -> dictionary(rs));
    }

    /**
     * How many entries of each book a search finds.
     *
     * @param sought what is sought
     * @return every book with its number, in order
     */
    public List<DtoDictionaryCount> counts(Sought sought) {
        return jdbc.query(found(sought) + "select d.code, coalesce(n.results, 0) "
                + "from dictionary d left join (select e.dictionary_id, count(*) as results from found f "
                + "join dictionary_entry e on e.pk_id = f.id group by e.dictionary_id) n on n.dictionary_id = d.pk_id "
                + "order by d.position", (rs, n) -> new DtoDictionaryCount(rs.getString(1), rs.getInt(2)), args(sought).toArray());
    }

    /**
     * One page of what a search finds.
     *
     * @param sought the words
     * @param likely what puts some entries before others
     * @param books  the codes of the books searched in; none for all
     * @param page   the page, from 0
     * @param size   the page's size
     * @return the entries, the best first
     */
    public List<Hit> hits(Sought sought, Likely likely, List<String> books, int page, int size) {
        List<Object> args = args(sought);
        args.addAll(List.of(String.join(",", likely.roots()), likely.word(), likely.raised(), books.isEmpty(), String.join(",", books), size,
                (long) page * size));
        return jdbc.query(found(sought) + LIKELY + "select p.code, e.source_number, e.head, " + ROOTS
                + ", e.root_inferred, e.volume, e.page, p.place, e.text from shown p "
                + "join dictionary_entry e on e.pk_id = p.id "
                + "order by p.place, p.longer, p.rank nulls last, p.book, p.position", (rs, n) -> new Hit(rs.getString(1), rs.getInt(2),
                rs.getString(3), roots(rs.getString(4)), rs.getBoolean(5), rs.getInt(6), rs.getObject(7, Integer.class), rs.getInt(8),
                rs.getString(9)), args.toArray());
    }

    /**
     * An entry.
     *
     * @param book   its book's code
     * @param number its number
     * @return the entry, or nothing
     */
    public Optional<Entry> entry(String book, int number) {
        return jdbc.query("select d.*, e.source_number, e.head, e.root_inferred, e.is_section, e.volume, e.page, "
                + "e.chapter, e.text, e.position as entry_position, " + ROOTS + " as roots from dictionary_entry e "
                + "join dictionary d on d.pk_id = e.dictionary_id where d.code = ? and e.source_number = ?", (rs, n) -> new Entry(
                dictionary(rs), rs.getString("head"), roots(rs.getString("roots")), rs.getBoolean("root_inferred"),
                rs.getBoolean("is_section"), rs.getInt("volume"), rs.getObject("page", Integer.class), rs.getString("chapter"),
                rs.getString("text"), rs.getInt("entry_position")), book, number).stream().findFirst();
    }

    /**
     * The entry at a place in a book.
     *
     * @param book     the book's code
     * @param position the place
     * @return the entry, or nothing when the book has none there
     */
    public Optional<DtoDictionaryLink> at(String book, int position) {
        return jdbc.query(LINK + "where d.code = ? and e.position = ?", (rs, n) -> link(rs), book, position).stream().findFirst();
    }

    /**
     * The entries of the same root as an entry, in every book.
     *
     * @param book   its book's code
     * @param number its number
     * @return the entries, in the books' order
     */
    public List<DtoDictionaryLink> sameRoot(String book, int number) {
        return jdbc.query(LINK + "where e.pk_id in (select o.entry_id "
                + "from dictionary_entry_root o join dictionary_entry_root r on r.root = o.root "
                + "join dictionary_entry t on t.pk_id = r.entry_id join dictionary b on b.pk_id = t.dictionary_id "
                + "where b.code = ? and t.source_number = ?) order by d.position, e.position", (rs, n) -> link(rs), book, number);
    }

    /**
     * The roots that begin with a letter, in no order.
     *
     * @param letter the letter
     * @param book   the code of the book asked, or {@code null} for all
     * @return the roots, each with its first entry
     */
    public List<DtoDictionaryRoot> rootsOf(String letter, String book) {
        return jdbc.query("select r.root, count(distinct d.pk_id), "
                + "(array_agg(d.code order by d.position, e.position))[1], "
                + "(array_agg(e.source_number order by d.position, e.position))[1], "
                + "(array_agg(e.head order by d.position, e.position))[1] from dictionary_entry_root r "
                + "join dictionary_entry e on e.pk_id = r.entry_id join dictionary d on d.pk_id = e.dictionary_id "
                + "where left(r.root, 1) = ? and (? or d.code = ?) group by r.root",
                (rs, n) -> new DtoDictionaryRoot(rs.getString(1), rs.getInt(2),
                        new DtoDictionaryLink(rs.getString(3), rs.getInt(4), rs.getString(5))),
                letter, book == null, book == null ? "" : book);
    }

    /**
     * The entries that answer, each at the best of its places: 0 its root, 1 its title, 2 its text with every word, 3 with any.
     *
     * @param sought what is sought
     * @return the beginning of the question: {@code found}
     */
    private static String found(Sought sought) {
        return "with hits as ("
                + "select entry_id as id, 0 as place from dictionary_entry_root where root = any(string_to_array(?, ',')) "
                + "union all select pk_id, 1 from dictionary_entry where search_vector @@ ?::tsquery "
                + "union all select pk_id, 2 from dictionary_entry where search_vector @@ ?::tsquery "
                + (sought.any() == null ? "" : "union all select pk_id, 3 from dictionary_entry where search_vector @@ ?::tsquery ")
                + "), found as (select id, min(place) as place from hits group by id) ";
    }

    /**
     * The values of {@link #found}.
     *
     * @param sought what is sought
     * @return its values, to which others may be added
     */
    private static List<Object> args(Sought sought) {
        List<Object> args = new ArrayList<>(List.of(String.join(",", sought.roots()), sought.head(), sought.text()));
        if (sought.any() != null) {
            args.add(sought.any());
        }
        return args;
    }

    /**
     * A row of {@link #LINK}.
     *
     * @param rs the row
     * @return the entry to go to
     * @throws SQLException if the row cannot be read
     */
    private static DtoDictionaryLink link(ResultSet rs) throws SQLException {
        return new DtoDictionaryLink(rs.getString(1), rs.getInt(2), rs.getString(3));
    }

    /**
     * A row of {@code dictionary}.
     *
     * @param rs the row
     * @return the book
     * @throws SQLException if the row cannot be read
     */
    private static DtoDictionary dictionary(ResultSet rs) throws SQLException {
        return new DtoDictionary(rs.getString("code"),
                DictionaryCategory.valueOf(rs.getString("category")), rs.getString("title"), rs.getString("author"),
                rs.getInt("death_year_hijri"), rs.getString("edition"), rs.getString("publisher"),
                rs.getString("source_url"), rs.getInt("entry_count"));
    }

    /**
     * The roots of a row.
     *
     * @param joined the roots joined by commas, or {@code null}
     * @return the roots
     */
    private static List<String> roots(String joined) {
        return joined == null ? List.of() : List.of(joined.split(","));
    }

    /**
     * What is sought, as the search of PostgreSQL takes it.
     *
     * @param roots the roots typed
     * @param head  the words in a title
     * @param text  the words in a text, the likeliest form
     * @param any   the other forms of the words, or {@code null} when there is one form
     */
    public record Sought(List<String> roots, String head, String text, String any) {
    }

    /**
     * What puts some of the entries with the word in their text before the others.
     *
     * @param roots  the roots the word may come from
     * @param word   the word
     * @param raised how many of these roots are put first
     */
    public record Likely(List<String> roots, String word, int raised) {
    }

    /**
     * An entry found.
     *
     * @param book         its book's code
     * @param number       its number
     * @param head         its title
     * @param roots        its roots
     * @param rootInferred whether its root is not the book's own
     * @param volume       its volume
     * @param page         its page, or {@code null}
     * @param place        where it answers, from 0
     * @param text         its text
     */
    public record Hit(String book, int number, String head, List<String> roots, boolean rootInferred, int volume, Integer page, int place,
            String text) {
    }

    /**
     * An entry's row.
     *
     * @param book         its book
     * @param head         its title
     * @param roots        its roots
     * @param rootInferred whether its root is not the book's own
     * @param section      whether it is a section of the book
     * @param volume       its volume
     * @param page         its page, or {@code null}
     * @param chapter      its chapter, or {@code null}
     * @param text         its text
     * @param position     its place in the book
     */
    public record Entry(DtoDictionary book, String head, List<String> roots, boolean rootInferred, boolean section, int volume,
            Integer page, String chapter, String text, int position) {
    }
}
