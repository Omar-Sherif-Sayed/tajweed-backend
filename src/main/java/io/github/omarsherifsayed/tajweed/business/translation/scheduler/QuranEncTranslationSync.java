package io.github.omarsherifsayed.tajweed.business.translation.scheduler;

import io.github.omarsherifsayed.tajweed.business.source.entity.ContentSync;
import io.github.omarsherifsayed.tajweed.business.source.repository.ContentSyncRepository;
import io.github.omarsherifsayed.tajweed.business.translation.client.QuranEncClient;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the QuranEnc translations chosen in {@value TranslationChoice#FILE} in the database, from QuranEnc's API — as
 * IslamHouse asked on 2026-12-15 (tajweed-docs {@code docs/permissions/answers/18-islamhouse-2026-12-15.md}): the text
 * unchanged, refreshed from the API, credited with its name and version.
 *
 * <p>Each run asks once for the list of translations and their versions; a translation is fetched whole (114
 * requests, {@code delay} apart) only when it is new, its version changed, or — for a key the list does not give —
 * its last check is older than {@code recheckAfter}. Its rows are replaced only when every one of the 6,236 ayahs came
 * once; otherwise the stored rows stay and the run is marked failed. The text and its footnotes are stored as received.
 */
@Slf4j
@Component
public class QuranEncTranslationSync {

    /** The code of this sync in {@code content_sync}. */
    public static final String CODE = "QURANENC_TRANSLATIONS";

    /** The ayahs of the Quran: a translation must hold them all. */
    private static final int AYAHS = 6236;

    /** The surahs. */
    private static final int SURAHS = 114;

    /** QuranEnc's API. */
    private final QuranEncClient client;

    /** The settings. */
    private final QuranEncProperties properties;

    /** Writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces a translation's rows in one transaction. */
    private final TransactionTemplate transaction;

    /** Records the runs. */
    private final ContentSyncRepository contentSyncRepository;

    /** The time. */
    private final Clock clock;

    /** Reads the answers. */
    private final JsonMapper json = JsonMapper.builder().build();

    /**
     * Creates the sync.
     *
     * @param client                QuranEnc's API
     * @param properties            the settings
     * @param jdbc                  the database
     * @param transaction           transactions
     * @param contentSyncRepository the runs' state
     * @param clock                 the time
     */
    public QuranEncTranslationSync(QuranEncClient client, QuranEncProperties properties, JdbcTemplate jdbc,
                                   TransactionTemplate transaction, ContentSyncRepository contentSyncRepository,
                                   Clock clock) {
        this.client = client;
        this.properties = properties;
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.contentSyncRepository = contentSyncRepository;
        this.clock = clock;
    }

    /**
     * Runs one sync.
     *
     * @return how many ayah rows were written
     */
    public synchronized int run() {
        ContentSync state = contentSyncRepository.findByCode(CODE).orElseGet(() -> new ContentSync(CODE));
        state.start(clock.instant());
        state = contentSyncRepository.save(state);
        int written = 0;
        List<String> failed = new ArrayList<>();
        try {
            List<TranslationChoice> chosen = TranslationChoice.of(TranslationChoice.QURANENC);
            removeUnchosen(chosen);
            Map<String, JsonNode> listed = listed();
            Map<String, Integer> ayahs = ayahIds();
            for (TranslationChoice c : chosen) {
                try {
                    written += sync(c, listed.get(c.sourceKey()), ayahs);
                } catch (RuntimeException e) {
                    failed.add(c.sourceKey());
                    log.warn("QuranEnc translation {} not refreshed: {}", c.sourceKey(), e.getMessage());
                }
            }
            if (failed.isEmpty()) {
                state.succeed(written, null, clock.instant());
            } else {
                state.fail(written, "not refreshed: " + failed, clock.instant());
            }
            log.info("QuranEnc translation sync finished: {} rows written, {} failed", written, failed.size());
        } catch (RuntimeException e) {
            state.fail(written, e.getMessage(), clock.instant());
            log.warn("QuranEnc translation sync stopped after {} rows: {}", written, e.getMessage());
        }
        contentSyncRepository.save(state);
        return written;
    }

    /**
     * Brings one translation up to date.
     *
     * @param c      the choice
     * @param listed its entry in QuranEnc's list, or {@code null} when the list does not give it
     * @param ayahs  our ayah ids by verse key
     * @return the rows written
     */
    private int sync(TranslationChoice c, JsonNode listed, Map<String, Integer> ayahs) {
        String version = listed == null ? null : text(listed.path("version"));
        Instant updatedAt = listed == null || !listed.path("last_update").canConvertToLong() ? null
                : Instant.ofEpochSecond(listed.path("last_update").asLong());
        String name = listed == null || text(listed.path("title")) == null ? c.name() : text(listed.path("title"));
        String translator = listed == null || text(listed.path("description")) == null ? c.translator()
                : text(listed.path("description"));
        jdbc.update("insert into translation (pk_id, provider, source_key, quranenc_key, name, translator, language, "
                + "sort_order) values (?, ?, ?, ?, ?, ?, ?, ?) on conflict (pk_id) do update set "
                + "source_key = excluded.source_key, quranenc_key = excluded.quranenc_key, name = excluded.name, "
                + "translator = excluded.translator, language = excluded.language, sort_order = excluded.sort_order, "
                + "updated_at = now()",
                c.id(), TranslationChoice.QURANENC, c.sourceKey(), c.quranEncKey(), name, translator, c.language(),
                c.sortOrder());
        if (!isDue(c.id(), version)) {
            jdbc.update("update translation set checked_at = ? where pk_id = ?", Timestamp.from(clock.instant()),
                    c.id());
            return 0;
        }
        List<Object[]> rows = fetch(c.sourceKey(), ayahs);
        Timestamp now = Timestamp.from(clock.instant());
        transaction.executeWithoutResult(status -> {
            jdbc.update("delete from translation_text where translation_id = ?", c.id());
            jdbc.batchUpdate("insert into translation_text (translation_id, source_record_id, ayah_id, text, footnotes, "
                    + "synced_at) values (" + c.id() + ", ?, ?, ?, ?, ?)", rows.stream()
                    .map(r -> new Object[] {r[0], r[1], r[2], r[3], now}).toList());
            jdbc.update("update translation set source_version = ?, source_updated_at = ?, checked_at = ? "
                    + "where pk_id = ?", version, updatedAt == null ? null : Timestamp.from(updatedAt), now, c.id());
        });
        log.info("QuranEnc translation {} kept: version {}, {} ayahs", c.sourceKey(), version, rows.size());
        return rows.size();
    }

    /**
     * Whether a translation must be fetched: it is not complete, its version changed, or — when QuranEnc lists no
     * version for it — its last check is older than {@code recheckAfter}.
     *
     * @param id      the translation
     * @param version the version QuranEnc lists, or {@code null}
     * @return {@code true} when it should be fetched
     */
    private boolean isDue(int id, String version) {
        Integer count = jdbc.queryForObject("select count(*) from translation_text where translation_id = ?",
                Integer.class, id);
        if (count == null || count != AYAHS) {
            return true;
        }
        Map<String, Object> row = jdbc.queryForMap("select source_version, checked_at from translation where pk_id = ?",
                id);
        if (version != null) {
            return !version.equals(row.get("source_version"));
        }
        Object checked = row.get("checked_at");
        Instant at = checked instanceof Timestamp t ? t.toInstant()
                : checked instanceof java.time.OffsetDateTime o ? o.toInstant() : null;
        return at == null || at.isBefore(clock.instant().minus(properties.recheckAfter()));
    }

    /**
     * Fetches a whole translation and checks it: every ayah of the Quran once, each one ours.
     *
     * @param key   the translation's key
     * @param ayahs our ayah ids by verse key
     * @return one row per ayah: QuranEnc's id, our ayah id, the text, the footnotes (or {@code null})
     */
    private List<Object[]> fetch(String key, Map<String, Integer> ayahs) {
        List<Object[]> rows = new ArrayList<>(AYAHS);
        Set<String> seen = new HashSet<>();
        for (int surah = 1; surah <= SURAHS; surah++) {
            pause();
            for (JsonNode r : json.readTree(client.surah(key, surah)).path("result")) {
                String verseKey = text(r.path("sura")) + ":" + text(r.path("aya"));
                Integer ayah = ayahs.get(verseKey);
                check(ayah != null && seen.add(verseKey) && String.valueOf(surah).equals(text(r.path("sura"))),
                        key + ": the ayah " + verseKey);
                String footnotes = r.path("footnotes").asString("");
                rows.add(new Object[] {Integer.parseInt(text(r.path("id"))), ayah,
                    r.path("translation").asString(""), footnotes.isBlank() ? null : footnotes});
            }
        }
        check(rows.size() == AYAHS && seen.size() == AYAHS, key + ": every ayah once (" + rows.size() + " came)");
        return rows;
    }

    /**
     * QuranEnc's list, by key.
     *
     * @return key → entry
     */
    private Map<String, JsonNode> listed() {
        Map<String, JsonNode> map = new HashMap<>();
        for (JsonNode n : json.readTree(client.translations("en")).path("translations")) {
            map.put(n.path("key").asString(""), n);
        }
        check(!map.isEmpty(), "QuranEnc's list of translations is not empty");
        return map;
    }

    /**
     * Removes the QuranEnc translations no longer chosen, with their texts.
     *
     * @param chosen the chosen ones
     */
    private void removeUnchosen(List<TranslationChoice> chosen) {
        List<Object> args = new ArrayList<>();
        args.add(TranslationChoice.QURANENC);
        StringBuilder in = new StringBuilder("0");
        for (TranslationChoice c : chosen) {
            in.append(",?");
            args.add(c.id());
        }
        int removed = jdbc.update("delete from translation where provider = ? and pk_id not in (" + in + ")",
                args.toArray());
        if (removed > 0) {
            log.info("QuranEnc translation sync: {} translation(s) no longer chosen removed with their texts", removed);
        }
    }

    /**
     * Our ayah ids, by the verse key {@code surah:ayah}.
     *
     * @return verse key → ayah id
     */
    private Map<String, Integer> ayahIds() {
        Map<String, Integer> map = new HashMap<>();
        jdbc.query("select surah_id, number_in_surah, pk_id from ayah", rs -> {
            map.put(rs.getInt(1) + ":" + rs.getInt(2), rs.getInt(3));
        });
        return map;
    }

    /**
     * A value as text — QuranEnc gives numbers as strings, and sometimes as numbers.
     *
     * @param n the value
     * @return its text, or {@code null} when missing or blank
     */
    private static String text(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) {
            return null;
        }
        String s = n.isString() ? n.asString() : n.toString();
        return s.isBlank() ? null : s.strip();
    }

    /**
     * Waits {@code delay}, so that QuranEnc receives one request at a time, gently.
     */
    private void pause() {
        if (properties.delay().isZero()) {
            return;
        }
        try {
            Thread.sleep(properties.delay());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("QuranEnc sync interrupted", e);
        }
    }

    /**
     * Stops a translation's refresh when a condition does not hold.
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
