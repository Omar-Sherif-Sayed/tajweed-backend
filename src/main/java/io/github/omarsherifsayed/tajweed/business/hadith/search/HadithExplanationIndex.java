package io.github.omarsherifsayed.tajweed.business.hadith.search;

import io.github.omarsherifsayed.tajweed.business.text.search.SearchWords;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Which hadiths of sunnah.com's collections HadeethEnc explains: the two are joined by the hadith's own words ({@link SameHadith}),
 * since HadeethEnc gives the numbers of half of its hadiths only. Kept in memory as keys; read when the application starts,
 * and again after one of the two syncs has finished.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HadithExplanationIndex {

    /** The database. */
    private final JdbcTemplate jdbc;

    /** What was joined, or {@code null} before the first reading. */
    private volatile Snapshot snapshot;

    /**
     * One reading of the database.
     *
     * @param syncs the syncs it was read after
     * @param byRow a hadith's row → the hadiths of HadeethEnc it is
     */
    private record Snapshot(String syncs, Map<Integer, List<Integer>> byRow) {
    }

    /**
     * Joins them once the application is ready, beside it, so that the first page does not wait.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        Thread.ofVirtual().name("hadith-explanation-index").start(() -> {
            try {
                current();
            } catch (RuntimeException e) {
                log.warn("The hadiths HadeethEnc explains were not read at the start: {}", e.toString());
            }
        });
    }

    /**
     * The hadiths of HadeethEnc a hadith is.
     *
     * @param row the hadith's row in {@code sunnah_hadith}
     * @return their ids, the nearest first; none when HadeethEnc does not explain it
     */
    public List<Integer> of(int row) {
        return current().byRow().getOrDefault(row, List.of());
    }

    /**
     * Reads the database again at the next question.
     */
    public void forget() {
        snapshot = null;
    }

    /**
     * What is joined now: read again when a sync has finished since, not while one is running.
     *
     * @return the reading
     */
    private Snapshot current() {
        Snapshot now = snapshot;
        String syncs = jdbc.queryForObject("select coalesce(string_agg(status || ' ' || last_finished_at, ' ' order by code), '') "
                + "from content_sync where code in ('SUNNAH_COM', 'HADEETHENC')", String.class);
        if (now != null && (Objects.equals(now.syncs(), syncs) || syncs.contains("RUNNING"))) {
            return now;
        }
        synchronized (this) {
            if (snapshot == null || snapshot == now) {
                snapshot = read(syncs);
            }
            return snapshot;
        }
    }

    /**
     * Joins the hadiths.
     *
     * @param syncs the last syncs
     * @return the reading
     */
    private Snapshot read(String syncs) {
        long start = System.nanoTime();
        Map<Integer, String> explained = new HashMap<>();
        jdbc.query("select hadith_id, hadeeth from hadeethenc_hadith_text where language = 'ar' and explanation <> ''",
                rs -> {
                    explained.put(rs.getInt(1), SearchWords.plain(rs.getString(2)));
                });
        SameHadith same = new SameHadith(explained);
        Map<Integer, List<Integer>> byRow = new HashMap<>();
        for (int book : jdbc.queryForList("select pk_id from sunnah_book", Integer.class)) {
            jdbc.query("select t.hadith_id, t.body from sunnah_hadith_text t join sunnah_hadith h on h.pk_id = t.hadith_id "
                    + "where h.book_id = ? and t.language = 'ar'", rs -> {
                        List<Integer> ids = same.in(SearchWords.plain(rs.getString(2)));
                        if (!ids.isEmpty()) {
                            byRow.put(rs.getInt(1), ids);
                        }
                    }, book);
        }
        log.info("Hadiths explained by HadeethEnc: {} of the collections, read in {} ms", byRow.size(),
                (System.nanoTime() - start) / 1_000_000);
        return new Snapshot(syncs, Map.copyOf(byRow));
    }
}
