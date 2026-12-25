package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import static io.github.omarsherifsayed.tajweed.business.dictionary.scheduler.DictionaryImport.check;

import io.github.omarsherifsayed.tajweed.business.dictionary.client.WordRootFileClient;
import io.github.omarsherifsayed.tajweed.business.dictionary.search.CorpusWords;
import io.github.omarsherifsayed.tajweed.business.source.entity.ContentSync;
import io.github.omarsherifsayed.tajweed.business.source.repository.ContentSyncRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reads the roots of the Quran's words from the Quranic Arabic Corpus ({@link WordRootManifest}): the file after its
 * SHA-256, every word beside the word at the same place in our text, the counts, then all the rows in one transaction.
 *
 * <p>Our text is only read. A word is kept as its place among the space-separated parts of {@code ayah.text_uthmani},
 * from 0, as in {@code mushaf_line}. A word that does not have the consonants of ours stops the import.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WordRootImport {

    /** The code of this import in {@code content_sync}. */
    public static final String CODE = "WORD_ROOTS";

    /** How many rows are written at a time. */
    private static final int BATCH = 1000;

    /** Reads the file. */
    private final WordRootFileClient client;

    /** Reads the ayahs and writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces the rows in one transaction. */
    private final TransactionTemplate transaction;

    /** Records the runs. */
    private final ContentSyncRepository contentSyncRepository;

    /** The time. */
    private final Clock clock;

    /**
     * Runs the import.
     *
     * @param manifest the file
     * @return how many rows were written; none when they are all there
     */
    public synchronized int run(WordRootManifest manifest) {
        ContentSync state = contentSyncRepository.findByCode(CODE).orElseGet(() -> new ContentSync(CODE));
        Integer kept = jdbc.queryForObject("select count(*) from ayah_word_root", Integer.class);
        boolean whole = manifest.sha256().equals(state.getSyncToken()) && kept != null && kept == manifest.wordRoots();
        state.start(clock.instant());
        state = contentSyncRepository.save(state);
        int written = 0;
        try {
            if (!whole) {
                List<Object[]> rows = rows(manifest);
                transaction.executeWithoutResult(status -> {
                    jdbc.update("delete from ayah_word_root");
                    jdbc.batchUpdate("insert into ayah_word_root (ayah_id, word, root) values (?, ?, ?)", rows, BATCH,
                            (ps, row) -> {
                                ps.setInt(1, (Integer) row[0]);
                                ps.setInt(2, (Integer) row[1]);
                                ps.setString(3, (String) row[2]);
                            });
                });
                written = rows.size();
            }
            state.succeed(written, manifest.sha256(), clock.instant());
            log.info("Word roots import finished: {} rows written", written);
        } catch (RuntimeException e) {
            state.fail(written, e.getMessage(), clock.instant());
            log.warn("Word roots import stopped: {}", e.getMessage());
        }
        contentSyncRepository.save(state);
        return written;
    }

    /**
     * Reads the file and finds the place of each word that has a root.
     *
     * @param manifest the file
     * @return the rows: ayah, place, root
     */
    private List<Object[]> rows(WordRootManifest manifest) {
        byte[] bytes = client.file();
        check(bytes != null && DictionaryImport.sha256(bytes).equals(manifest.sha256()), "the checksum of the corpus");
        Map<Integer, List<CorpusWords.Word>> corpus = CorpusWords.read(new String(bytes, StandardCharsets.UTF_8));
        check(corpus.size() == manifest.ayahs(), "the ayahs of the corpus: " + corpus.size());
        int words = corpus.values().stream().mapToInt(List::size).sum();
        check(words == manifest.words(), "the words of the corpus: " + words);
        List<Object[]> rows = new ArrayList<>(manifest.wordRoots());
        Set<String> roots = new HashSet<>();
        Set<Integer> placed = new HashSet<>();
        jdbc.query("select pk_id, surah_id, number_in_surah, basmala_word_count, text_uthmani from ayah", rs -> {
            int surah = rs.getInt(2);
            int ayah = rs.getInt(3);
            List<CorpusWords.Word> its = corpus.get(CorpusWords.key(surah, ayah));
            if (its == null) {
                return;
            }
            placed.add(CorpusWords.key(surah, ayah));
            List<Integer> joined = manifest.joined().stream().filter(j -> j.surah() == surah && j.ayah() == ayah)
                    .map(WordRootManifest.Joined::word).toList();
            int[] places = places(rs.getString(5).split(" "), rs.getInt(4), its, joined, surah + ":" + ayah);
            for (int i = 0; i < places.length; i++) {
                for (String root : its.get(i).roots()) {
                    rows.add(new Object[] {rs.getInt(1), places[i], root});
                    roots.add(root);
                }
            }
        });
        check(placed.size() == corpus.size(), "an ayah of ours for each of the corpus: " + placed.size());
        check(rows.size() == manifest.wordRoots(), "the words with a root: " + rows.size());
        check(roots.size() == manifest.roots(), "the roots: " + roots.size());
        return rows;
    }

    /**
     * The places of the corpus's words in an ayah of ours, each word proved by its consonants.
     *
     * @param parts   the parts of our text between its spaces
     * @param basmala how many of them are the basmala written before the ayah, which the corpus leaves out
     * @param words   the corpus's words
     * @param joined  the numbers, from 1, of its words that are two in our text
     * @param ayah    the ayah, to name it in a failure
     * @return the place of each word; the first of the two for a joined one
     */
    private static int[] places(String[] parts, int basmala, List<CorpusWords.Word> words, List<Integer> joined,
                                String ayah) {
        List<Integer> ours = new ArrayList<>();
        for (int i = basmala; i < parts.length; i++) {
            if (CorpusWords.isWord(parts[i])) {
                ours.add(i);
            }
        }
        check(ours.size() == words.size() + joined.size(), "the number of words in " + ayah);
        int[] places = new int[words.size()];
        int next = 0;
        for (int w = 0; w < words.size(); w++) {
            places[w] = ours.get(next++);
            String text = parts[places[w]];
            if (joined.contains(w + 1)) {
                text += parts[ours.get(next++)];
            }
            check(CorpusWords.consonants(text).equals(words.get(w).consonants()), "word " + (w + 1) + " of " + ayah);
        }
        return places;
    }
}
