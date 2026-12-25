package io.github.omarsherifsayed.tajweed.business.dictionary.service.impl;

import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaries;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionary;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryCount;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryEntry;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryHit;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryLink;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryRoot;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryRoots;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionarySearch;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoTextRange;
import io.github.omarsherifsayed.tajweed.business.dictionary.enums.DictionaryCategory;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryImport;
import io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryManifest;
import io.github.omarsherifsayed.tajweed.business.dictionary.search.DictionaryWords;
import io.github.omarsherifsayed.tajweed.business.dictionary.service.DictionaryRetrievalService;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the tables of V1_10_0 and V1_11_0. A search asks the root list and the index of the words ({@link DictionaryWords}); each
 * entry counts once, at its best place. The texts are never changed: a snippet is cut between two words, and the places
 * found are given beside it.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DictionaryRetrievalServiceImpl implements DictionaryRetrievalService {

    /** The project the files come from. */
    private static final DtoCredit CREDIT = credit();

    /** The words shown before the first place found. */
    private static final int WORDS_BEFORE = 10;

    /** The words shown after it. */
    private static final int WORDS_AFTER = 30;

    /** An entry's roots, joined by commas. */
    private static final String ROOTS = "(select string_agg(r.root, ',' order by r.root) from dictionary_entry_root r "
            + "where r.entry_id = e.pk_id)";

    /** How many of the roots a word may come from stand before the other places in the texts. */
    private static final int RAISED_ROOTS = 3;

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
     * {@inheritDoc}
     *
     * @return {@code true} when the last import ended well
     */
    @Override
    public boolean isLoaded() {
        return Boolean.TRUE.equals(jdbc.queryForObject("select exists (select 1 from content_sync where code = ? "
                + "and status = 'OK')", Boolean.class, DictionaryImport.CODE));
    }

    /**
     * {@inheritDoc}
     *
     * @return the books
     */
    @Override
    public DtoDictionaries getDictionaries() {
        return new DtoDictionaries(jdbc.query("select d.* from dictionary d order by d.position",
                (rs, n) -> dictionary(rs)), CREDIT);
    }

    /**
     * {@inheritDoc}
     *
     * @param q            what was typed
     * @param dictionaries the chosen books
     * @param page         the page
     * @param size         results a page
     * @return the results
     */
    @Override
    public DtoDictionarySearch search(String q, List<String> dictionaries, int page, int size) {
        List<String> forms = DictionaryWords.forms(q);
        if (forms.isEmpty()) {
            throw new BaseException(ErrorCode.INVALID_REQUEST);
        }
        List<Object> args = new ArrayList<>(List.of(String.join(",", DictionaryWords.roots(q)),
                DictionaryWords.headQuery(forms), DictionaryWords.textQuery(forms, true)));
        StringBuilder found = new StringBuilder("with hits as ("
                + "select entry_id as id, 0 as place from dictionary_entry_root where root = any(string_to_array(?, ',')) "
                + "union all select pk_id, 1 from dictionary_entry where search_vector @@ ?::tsquery "
                + "union all select pk_id, 2 from dictionary_entry where search_vector @@ ?::tsquery ");
        if (forms.size() > 1) {
            found.append("union all select pk_id, 3 from dictionary_entry where search_vector @@ ?::tsquery ");
            args.add(DictionaryWords.textQuery(forms, false));
        }
        found.append("), found as (select id, min(place) as place from hits group by id) ");
        List<DtoDictionaryCount> counts = jdbc.query(found + "select d.code, coalesce(n.results, 0) "
                + "from dictionary d left join (select e.dictionary_id, count(*) as results from found f "
                + "join dictionary_entry e on e.pk_id = f.id group by e.dictionary_id) n on n.dictionary_id = d.pk_id "
                + "order by d.position", (rs, n) -> new DtoDictionaryCount(rs.getString(1), rs.getInt(2)), args.toArray());
        int total = counts.stream().filter(c -> dictionaries.isEmpty() || dictionaries.contains(c.dictionary()))
                .mapToInt(DtoDictionaryCount::count).sum();
        args.addAll(List.of(String.join(",", DictionaryWords.likelyRoots(q)), forms.getFirst(), RAISED_ROOTS,
                dictionaries.isEmpty(), String.join(",", dictionaries), size, (long) page * size));
        List<DtoDictionaryHit> results = jdbc.query(found + LIKELY + "select p.code, e.source_number, e.head, " + ROOTS
                + ", e.root_inferred, e.volume, e.page, p.place, e.text from shown p "
                + "join dictionary_entry e on e.pk_id = p.id "
                + "order by p.place, p.longer, p.rank nulls last, p.book, p.position", (rs, n) -> hit(rs, forms), args.toArray());
        return new DtoDictionarySearch(total, page, size, counts, results);
    }

    /**
     * {@inheritDoc}
     *
     * @param dictionary the book's code
     * @param number     the entry's number
     * @param q          the search it was opened from, or {@code null}
     * @return the entry
     */
    @Override
    public DtoDictionaryEntry getEntry(String dictionary, int number, String q) {
        List<DtoDictionaryLink> sameRoot = jdbc.query(LINK + "where e.pk_id in (select o.entry_id "
                + "from dictionary_entry_root o join dictionary_entry_root r on r.root = o.root "
                + "join dictionary_entry t on t.pk_id = r.entry_id join dictionary b on b.pk_id = t.dictionary_id "
                + "where b.code = ? and t.source_number = ?) order by d.position, e.position",
                (rs, n) -> link(rs), dictionary, number);
        return jdbc.query("select d.*, e.source_number, e.head, e.root_inferred, e.is_section, e.volume, e.page, "
                + "e.chapter, e.text, e.position as entry_position, " + ROOTS + " as roots from dictionary_entry e "
                + "join dictionary d on d.pk_id = e.dictionary_id where d.code = ? and e.source_number = ?", (rs, n) -> {
                    String text = rs.getString("text");
                    int position = rs.getInt("entry_position");
                    List<DictionaryWords.Word> words = q == null ? List.of() : DictionaryWords.of(text);
                    return new DtoDictionaryEntry(dictionary(rs), number, rs.getString("head"),
                            roots(rs.getString("roots")), rs.getBoolean("root_inferred"), rs.getBoolean("is_section"),
                            rs.getInt("volume"), rs.getObject("page", Integer.class), rs.getString("chapter"), text,
                            marks(words, q == null ? List.of() : DictionaryWords.forms(q), 0, text.length()),
                            neighbour(dictionary, position - 1), neighbour(dictionary, position + 1), sameRoot);
                }, dictionary, number).stream().findFirst()
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_DICTIONARY_ENTRY));
    }

    /**
     * {@inheritDoc}
     *
     * @param letter     the first letter
     * @param dictionary the book's code, or {@code null}
     * @return the roots
     */
    @Override
    public DtoDictionaryRoots getRoots(String letter, String dictionary) {
        List<DtoDictionaryRoot> roots = new ArrayList<>(jdbc.query("select r.root, count(distinct d.pk_id), "
                + "(array_agg(d.code order by d.position, e.position))[1], "
                + "(array_agg(e.source_number order by d.position, e.position))[1], "
                + "(array_agg(e.head order by d.position, e.position))[1] from dictionary_entry_root r "
                + "join dictionary_entry e on e.pk_id = r.entry_id join dictionary d on d.pk_id = e.dictionary_id "
                + "where left(r.root, 1) = ? and (? or d.code = ?) group by r.root",
                (rs, n) -> new DtoDictionaryRoot(rs.getString(1), rs.getInt(2),
                        new DtoDictionaryLink(rs.getString(3), rs.getInt(4), rs.getString(5))),
                letter, dictionary == null, dictionary == null ? "" : dictionary));
        roots.sort(Comparator.comparing(DtoDictionaryRoot::root));
        return new DtoDictionaryRoots(letter, roots);
    }

    /**
     * A result: the beginning of the text when the root or the title was found, otherwise the words around the first
     * place found.
     *
     * @param rs    the row
     * @param forms the forms of the query
     * @return the result
     * @throws SQLException if the row cannot be read
     */
    private static DtoDictionaryHit hit(ResultSet rs, List<String> forms) throws SQLException {
        DtoDictionaryHit.Match match = DtoDictionaryHit.Match.values()[rs.getInt(8)];
        String text = rs.getString(9);
        List<DictionaryWords.Word> words = DictionaryWords.of(text);
        List<int[]> places = DictionaryWords.find(words, forms);
        boolean fromStart = match == DtoDictionaryHit.Match.ROOT || match == DtoDictionaryHit.Match.HEAD
                || places.isEmpty();
        int first = fromStart ? 0 : Math.max(0, places.getFirst()[0] - WORDS_BEFORE);
        int last = (fromStart ? 0 : places.getFirst()[1]) + WORDS_AFTER;
        int start = first == 0 ? 0 : words.get(first).start();
        int end = last >= words.size() - 1 ? text.length() : words.get(last).end();
        return new DtoDictionaryHit(rs.getString(1), rs.getInt(2), rs.getString(3), roots(rs.getString(4)),
                rs.getBoolean(5), rs.getInt(6), rs.getObject(7, Integer.class), match, text.substring(start, end),
                marks(words, forms, start, end), start > 0, end < text.length());
    }

    /**
     * The places of the query inside a part of a text.
     *
     * @param words the text's words
     * @param forms the forms of the query
     * @param start where the part starts
     * @param end   where it ends
     * @return the places, counted from the part's start
     */
    private static List<DtoTextRange> marks(List<DictionaryWords.Word> words, List<String> forms, int start, int end) {
        return DictionaryWords.find(words, forms).stream()
                .map(p -> new DtoTextRange(words.get(p[0]).start() - start, words.get(p[1]).end() - start))
                .filter(r -> r.start() >= 0 && r.end() <= end - start).toList();
    }

    /**
     * The entry at a place in a book.
     *
     * @param dictionary the book's code
     * @param position   the place
     * @return the entry, or {@code null} when the book has none there
     */
    private DtoDictionaryLink neighbour(String dictionary, int position) {
        return jdbc.query(LINK + "where d.code = ? and e.position = ?", (rs, n) -> link(rs), dictionary, position)
                .stream().findFirst().orElse(null);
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
     * The project's name, address and terms, from the list of books.
     *
     * @return the credit
     */
    private static DtoCredit credit() {
        DictionaryManifest.Source source = DictionaryManifest.read().source();
        return new DtoCredit(source.name(), source.url(), source.licence());
    }
}
