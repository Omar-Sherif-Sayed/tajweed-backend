package io.github.omarsherifsayed.tajweed.business.meaning.scheduler;

import io.github.omarsherifsayed.tajweed.business.source.entity.ContentSync;
import io.github.omarsherifsayed.tajweed.business.source.repository.ContentSyncRepository;
import io.github.omarsherifsayed.tajweed.business.translation.client.QuranEncClient;
import io.github.omarsherifsayed.tajweed.business.translation.scheduler.QuranEncProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps «معاني الكلمات» in the database, from QuranEnc's API: under each ayah, its difficult words with their meanings.
 *
 * <p>The API lists no version for it, so the whole book is asked for again (114 requests, {@code tajweed.quranenc.delay} apart)
 * when the last good look is older than {@code tajweed.quranenc.recheck-after}. The rows are replaced only when all 6,236 ayahs
 * came once; otherwise the kept ones stay. The text is stored as received; an ayah without a meaning has no row. The checksum of
 * the whole text is kept as the state's token: when it is not the reviewed one, the version we know is no longer the
 * text's, so it is not shown until {@link WordMeaningManifest#FILE} is brought up to date.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WordMeaningSync {

    /** The code of this sync in {@code content_sync}. */
    public static final String CODE = "QURANENC_WORD_MEANINGS";

    /** The ayahs of the Quran: the book must answer for them all. */
    private static final int AYAHS = 6236;

    /** The surahs. */
    private static final int SURAHS = 114;

    /** How many rows are written at a time. */
    private static final int BATCH = 1000;

    /** QuranEnc's API. */
    private final QuranEncClient client;

    /** The pause between two requests, and how old a look may be. */
    private final QuranEncProperties properties;

    /** Reads the ayahs and writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces the rows in one transaction. */
    private final TransactionTemplate transaction;

    /** Records the runs. */
    private final ContentSyncRepository contentSyncRepository;

    /** The time. */
    private final Clock clock;

    /** Reads the answers. */
    private final JsonMapper json = JsonMapper.builder().build();

    /**
     * Runs one sync.
     *
     * @param book the book
     * @return how many ayahs were written; none when the last look is recent enough
     */
    public synchronized int run(WordMeaningManifest.QuranEncBook book) {
        ContentSync state = contentSyncRepository.findByCode(CODE).orElseGet(() -> new ContentSync(CODE));
        Integer kept = jdbc.queryForObject("select count(*) from ayah_word_meaning", Integer.class);
        if (kept != null && kept > 0 && state.getLastSuccessAt() != null
                && state.getLastSuccessAt().isAfter(clock.instant().minus(properties.recheckAfter()))) {
            log.info("Word meanings: the last look, {}, is recent enough", state.getLastSuccessAt());
            return 0;
        }
        state.start(clock.instant());
        state = contentSyncRepository.save(state);
        int written = 0;
        try {
            List<Object[]> rows = new ArrayList<>();
            String checksum = fetch(book.key(), rows);
            Timestamp now = Timestamp.from(clock.instant());
            transaction.executeWithoutResult(status -> {
                jdbc.update("delete from ayah_word_meaning");
                jdbc.batchUpdate("insert into ayah_word_meaning (ayah_id, text, synced_at) values (?, ?, ?)", rows, BATCH,
                        (ps, row) -> {
                            ps.setInt(1, (Integer) row[0]);
                            ps.setString(2, (String) row[1]);
                            ps.setTimestamp(3, now);
                        });
            });
            written = rows.size();
            state.succeed(written, checksum, clock.instant());
            if (!checksum.equals(book.sha256())) {
                state.note("The text is not the reviewed one: read its version on " + book.url() + " and bring "
                        + WordMeaningManifest.FILE + " up to date");
                log.warn("Word meanings: the text changed (now {}); its version must be read on {}", checksum, book.url());
            }
            log.info("Word meanings sync finished: {} ayahs written", written);
        } catch (RuntimeException e) {
            state.fail(written, e.getMessage(), clock.instant());
            log.warn("Word meanings sync stopped: {}", e.getMessage());
        }
        contentSyncRepository.save(state);
        return written;
    }

    /**
     * Asks for the whole book and checks it: every ayah of the Quran once, each one ours.
     *
     * @param key  the book's key
     * @param rows filled with one row for each ayah that has a meaning: our ayah id, the text
     * @return the checksum of the whole: a line for each row, «surah:ayah», a tab and the text
     */
    private String fetch(String key, List<Object[]> rows) {
        Map<String, Integer> ayahs = new HashMap<>();
        jdbc.query("select surah_id, number_in_surah, pk_id from ayah", rs -> {
            ayahs.put(rs.getInt(1) + ":" + rs.getInt(2), rs.getInt(3));
        });
        MessageDigest digest = sha256();
        Set<String> seen = new HashSet<>();
        for (int surah = 1; surah <= SURAHS; surah++) {
            pause();
            for (JsonNode r : json.readTree(client.surah(key, surah)).path("result")) {
                String ayah = surah + ":" + r.path("aya").asString("");
                check(ayahs.containsKey(ayah) && r.path("sura").asString("").equals(String.valueOf(surah)) && seen.add(ayah),
                        "the ayah " + ayah);
                String text = r.path("translation").asString("");
                if (!text.isBlank()) {
                    rows.add(new Object[] {ayahs.get(ayah), text});
                    digest.update((ayah + "\t" + text + "\n").getBytes(StandardCharsets.UTF_8));
                }
            }
        }
        check(seen.size() == AYAHS, "every ayah once (" + seen.size() + " came)");
        check(!rows.isEmpty(), "a meaning in it");
        return HexFormat.of().formatHex(digest.digest());
    }

    /**
     * Waits, so that QuranEnc receives one request at a time, gently.
     */
    private void pause() {
        try {
            Thread.sleep(properties.delay());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("the word meanings sync was interrupted", e);
        }
    }

    /**
     * A new SHA-256.
     *
     * @return the digest
     */
    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is part of every JDK", e);
        }
    }

    /**
     * Stops the sync when a condition does not hold.
     *
     * @param condition what must be true
     * @param what      what was checked
     */
    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("check failed: " + what);
        }
    }
}
