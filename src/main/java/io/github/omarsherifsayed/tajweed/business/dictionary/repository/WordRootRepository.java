package io.github.omarsherifsayed.tajweed.business.dictionary.repository;

import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoDictionaryLink;
import io.github.omarsherifsayed.tajweed.business.dictionary.schema.response.DtoWordRoot;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the roots of the Quran's words ({@code ayah_word_root}), and goes between them and the entries of the dictionary.
 */
@Repository
@RequiredArgsConstructor
public class WordRootRepository {

    /** The places of an entry's roots in the Quran: an ayah and a word. */
    private static final String PLACES = "from (select distinct ayah_id, word from ayah_word_root where root in (select root "
            + "from dictionary_entry_root where entry_id = ?)) p ";

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The words of an ayah that have a root in the dictionary.
     *
     * @param ayah the ayah's key
     * @param book the code of the book opened first
     * @return the words with their roots, each with the entry to open
     */
    public List<DtoWordRoot> words(int ayah, String book) {
        return jdbc.query("with wanted as (select word, root from ayah_word_root where ayah_id = ?), "
                + "first as (select distinct on (r.root) r.root, d.code, e.source_number, e.head from dictionary_entry_root r "
                + "join dictionary_entry e on e.pk_id = r.entry_id join dictionary d on d.pk_id = e.dictionary_id "
                + "where r.root in (select root from wanted) "
                + "order by r.root, d.code <> ?, d.position, e.is_section, e.root_inferred, e.position) "
                + "select w.word, w.root, f.code, f.source_number, f.head from wanted w join first f on f.root = w.root "
                + "order by w.word, w.root", (rs, n) -> new DtoWordRoot(rs.getInt(1), rs.getString(2),
                        new DtoDictionaryLink(rs.getString(3), rs.getInt(4), rs.getString(5))),
                ayah, book);
    }

    /**
     * The key of an entry.
     *
     * @param book   its book's code
     * @param number its number
     * @return its key, or nothing
     */
    public Optional<Integer> entry(String book, int number) {
        return jdbc.queryForList("select e.pk_id from dictionary_entry e join dictionary d on d.pk_id = e.dictionary_id "
                + "where d.code = ? and e.source_number = ?", Integer.class, book, number).stream().findFirst();
    }

    /**
     * How often the roots of an entry come in the Quran.
     *
     * @param entry the entry's key
     * @return the ayahs and the words
     */
    public Count count(int entry) {
        return jdbc.queryForObject("select count(distinct ayah_id), count(*) " + PLACES,
                (rs, n) -> new Count(rs.getInt(1), rs.getInt(2)), entry);
    }

    /**
     * One page of the ayahs that hold a word of an entry's roots.
     *
     * @param entry the entry's key
     * @param page  the page, from 0
     * @param size  ayahs a page
     * @return an ayah's key → the places of the words in it, in the mushaf's order
     */
    public SequencedMap<Integer, List<Integer>> ayahs(int entry, int page, int size) {
        SequencedMap<Integer, List<Integer>> words = new LinkedHashMap<>();
        jdbc.query("select ayah_id, string_agg(word::text, ',' order by word) " + PLACES
                + "group by ayah_id order by ayah_id limit ? offset ?", rs -> {
                    words.put(rs.getInt(1), Stream.of(rs.getString(2).split(",")).map(Integer::valueOf).toList());
                }, entry, size, (long) page * size);
        return words;
    }

    /**
     * How often roots come in the Quran.
     *
     * @param ayahs the ayahs
     * @param words the words
     */
    public record Count(int ayahs, int words) {
    }
}
