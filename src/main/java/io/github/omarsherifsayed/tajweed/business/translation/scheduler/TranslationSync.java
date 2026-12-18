package io.github.omarsherifsayed.tajweed.business.translation.scheduler;

import io.github.omarsherifsayed.tajweed.business.source.entity.ContentSync;
import io.github.omarsherifsayed.tajweed.business.source.repository.ContentSyncRepository;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationClient;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationException;
import io.github.omarsherifsayed.tajweed.business.tafsir.client.QuranFoundationProperties;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Keeps the chosen translations ({@value TranslationChoice#FILE}) in the database through the Quran Foundation's
 * Content Sync — the same steps as the tafsirs: the names from {@code /api/v4/resources/translations}; the sync from a
 * bootstrap, then from the stored token; a whole translation replaced from its snapshot (all 6,236 ayahs, checked
 * before it replaces the old rows), a row added, changed or removed; a new bootstrap when the API asks for one. The
 * text is stored as received, its footnote marks included.
 */
@Slf4j
@Component
public class TranslationSync {

    /** The code of this sync in {@code content_sync}. */
    public static final String CODE = "QF_TRANSLATIONS";

    /** The API's error types after which the sync starts again from a bootstrap. */
    private static final List<String> RESTART = List.of("resync_required", "token_filter_mismatch",
            "cursor_filter_mismatch");

    /** The ayahs of the Quran: a snapshot must hold them all. */
    private static final int AYAHS = 6236;

    /** The Quran Foundation's API. */
    private final QuranFoundationClient client;

    /** The settings. */
    private final QuranFoundationProperties properties;

    /** Writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces a translation's rows in one transaction. */
    private final TransactionTemplate transaction;

    /** Records the runs. */
    private final ContentSyncRepository contentSyncRepository;

    /** The time. */
    private final Clock clock;

    /**
     * Creates the sync.
     *
     * @param client                the Quran Foundation's API
     * @param properties            the settings
     * @param jdbc                  the database
     * @param transaction           transactions
     * @param contentSyncRepository the runs' state
     * @param clock                 the time
     */
    public TranslationSync(QuranFoundationClient client, QuranFoundationProperties properties, JdbcTemplate jdbc,
                           TransactionTemplate transaction, ContentSyncRepository contentSyncRepository, Clock clock) {
        this.client = client;
        this.properties = properties;
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.contentSyncRepository = contentSyncRepository;
        this.clock = clock;
    }

    /**
     * Whether a sync is due: the credentials are set, and the last sync never finished or is older than
     * {@code refreshAfter}.
     *
     * @return {@code true} when it should run
     */
    public boolean isDue() {
        if (!properties.hasCredentials()) {
            return false;
        }
        return contentSyncRepository.findByCode(CODE)
                .map(s -> s.getLastSuccessAt() == null || !ContentSync.OK.equals(s.getStatus())
                        || s.getLastSuccessAt().isBefore(clock.instant().minus(properties.refreshAfter())))
                .orElse(true);
    }

    /**
     * Runs one sync.
     *
     * @return how many rows were written
     */
    public int run() {
        if (!properties.hasCredentials()) {
            log.info("Translation sync off: QF_CLIENT_ID and QF_CLIENT_SECRET are not set");
            return 0;
        }
        ContentSync state = contentSyncRepository.findByCode(CODE).orElseGet(() -> new ContentSync(CODE));
        state.start(clock.instant());
        state = contentSyncRepository.save(state);
        int[] written = {0};
        try {
            Map<Integer, TranslationChoice> chosen = new LinkedHashMap<>();
            for (TranslationChoice c : TranslationChoice.of(TranslationChoice.QURAN_FOUNDATION)) {
                chosen.put(c.id(), c);
            }
            List<Integer> missing = new ArrayList<>(chosen.keySet());
            chosen = syncNames(chosen);
            missing.removeAll(chosen.keySet());
            if (chosen.isEmpty()) {
                state.succeed(0, state.getSyncToken(), clock.instant());
                state.note("none of the chosen translations is offered here: " + missing);
                contentSyncRepository.save(state);
                return 0;
            }
            String token;
            try {
                token = syncChanges(chosen, state.getSyncToken(), written);
            } catch (QuranFoundationException e) {
                if (!RESTART.contains(e.getType())) {
                    throw e;
                }
                log.info("Content Sync asked to start again ({}): bootstrap", e.getType());
                token = syncChanges(chosen, null, written);
            }
            state.succeed(written[0], token, clock.instant());
            if (!missing.isEmpty()) {
                state.note("not offered here: " + missing);
                log.warn("Translation sync: {} not offered by this environment", missing);
            }
            log.info("Translation sync finished: {} rows written", written[0]);
        } catch (RuntimeException e) {
            state.fail(written[0], e.getMessage(), clock.instant());
            log.warn("Translation sync stopped after {} rows: {}", written[0], e.getMessage());
        }
        contentSyncRepository.save(state);
        return written[0];
    }

    /**
     * The translations' names, for the chosen ones the environment offers; a chosen one it does not offer is skipped,
     * and a kept one of the Quran Foundation no longer chosen is removed with its texts (QuranEnc's rows are left to
     * {@link QuranEncTranslationSync}).
     *
     * @param chosen resource id → choice
     * @return the chosen translations it offers, in the same order
     */
    private Map<Integer, TranslationChoice> syncNames(Map<Integer, TranslationChoice> chosen) {
        Map<Integer, JsonNode> offered = new HashMap<>();
        for (JsonNode n : client.get("/api/v4/resources/translations").path("translations")) {
            offered.put(n.path("id").asInt(), n);
        }
        String ids = String.join(",", chosen.keySet().stream().map(String::valueOf).toList());
        int removed = jdbc.update("delete from translation where provider = ? and pk_id not in (" + ids + ")",
                TranslationChoice.QURAN_FOUNDATION);
        if (removed > 0) {
            log.info("Translation sync: {} translation(s) no longer chosen removed with their texts", removed);
        }
        Map<Integer, TranslationChoice> kept = new LinkedHashMap<>();
        for (TranslationChoice c : chosen.values()) {
            JsonNode n = offered.get(c.id());
            if (n == null) {
                continue;
            }
            kept.put(c.id(), c);
            jdbc.update("insert into translation (pk_id, provider, source_key, quranenc_key, name, translator, "
                    + "language, sort_order) values (?, ?, ?, ?, ?, ?, ?, ?) on conflict (pk_id) do update set "
                    + "source_key = excluded.source_key, quranenc_key = excluded.quranenc_key, name = excluded.name, "
                    + "translator = excluded.translator, language = excluded.language, "
                    + "sort_order = excluded.sort_order, updated_at = now()",
                    c.id(), TranslationChoice.QURAN_FOUNDATION, c.sourceKey(), c.quranEncKey(),
                    n.path("name").asString(c.name()), c.translator(), c.language(), c.sortOrder());
        }
        return kept;
    }

    /**
     * Follows the sync from a token (or a bootstrap) to its end and applies every change.
     *
     * @param chosen  the chosen translations
     * @param token   the stored token, or {@code null} for a bootstrap
     * @param written counts the rows written
     * @return the token to store
     */
    private String syncChanges(Map<Integer, TranslationChoice> chosen, String token, int[] written) {
        StringBuilder filter = new StringBuilder("translations:");
        for (Integer id : chosen.keySet()) {
            filter.append(filter.length() == "translations:".length() ? "" : "%2C").append(id);
        }
        String next = "/api/v4/resources/sync?per_page=100&resources=" + filter
                + (token == null ? "&bootstrap=true" : "&sync_token=" + token);
        String last = token;
        Map<String, Integer> ayahs = ayahIds();
        while (next != null) {
            JsonNode sync = client.get(next).path("sync");
            for (JsonNode m : sync.path("mutations")) {
                apply(m, chosen, ayahs, written);
            }
            if (sync.path("has_more").asBoolean(false)) {
                String url = sync.path("next_page_url").asString(null);
                check(url != null, "next_page_url when has_more");
                next = url;
            } else {
                last = sync.path("next_sync_token").asString(last);
                next = null;
            }
        }
        return last;
    }

    /**
     * Applies one change.
     *
     * @param m       the mutation
     * @param chosen  the chosen translations
     * @param ayahs   our ayah ids by verse key
     * @param written counts the rows written
     */
    private void apply(JsonNode m, Map<Integer, TranslationChoice> chosen, Map<String, Integer> ayahs, int[] written) {
        if (!"translations".equals(m.path("resource_group").asString())) {
            return;
        }
        int resource = m.path("resource_id").asInt();
        if (!chosen.containsKey(resource)) {
            return;
        }
        switch (m.path("type").asString()) {
            case "RESOURCE_CREATE", "RESOURCE_INVALIDATE" -> {
                String url = m.path("snapshot_url").asString(null);
                if (url == null) {
                    log.warn("translation {}: no snapshot ({})", resource, m.path("unavailable_reason").asString(""));
                    return;
                }
                written[0] += replace(resource, client.get(url), ayahs);
            }
            case "RESOURCE_DELETE" -> jdbc.update("delete from translation_text where translation_id = ?", resource);
            case "ROW_CREATE", "ROW_UPDATE" -> {
                upsert(resource, m.path("data"), ayahs);
                written[0]++;
            }
            case "ROW_DELETE" -> jdbc.update("delete from translation_text where translation_id = ? "
                    + "and source_record_id = ?", resource, Integer.parseInt(m.path("record_key").asString()));
            default -> {
                // RESOURCE_UPDATE: a freshness marker only
            }
        }
    }

    /**
     * Replaces a translation's rows with its snapshot, in one transaction — only when the snapshot holds every ayah
     * once; otherwise the stored rows are kept and the run fails.
     *
     * @param resource the translation
     * @param snapshot the snapshot
     * @param ayahs    our ayah ids by verse key
     * @return the rows written
     */
    private int replace(int resource, JsonNode snapshot, Map<String, Integer> ayahs) {
        JsonNode records = snapshot.path("records");
        check(snapshot.path("resource_id").asInt() == resource, "the snapshot of translation " + resource);
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (JsonNode r : records) {
            keys.add(r.path("verse_key").asString(""));
        }
        check(records.size() == AYAHS && keys.size() == AYAHS && ayahs.keySet().containsAll(keys),
                "every ayah once in the snapshot of translation " + resource + " (" + records.size() + " records)");
        Integer n = transaction.execute(status -> {
            jdbc.update("delete from translation_text where translation_id = ?", resource);
            int count = 0;
            for (JsonNode r : records) {
                upsert(resource, r, ayahs);
                count++;
            }
            return count;
        });
        return n == null ? 0 : n;
    }

    /**
     * Stores one row as received.
     *
     * @param resource the translation
     * @param row      the row: {@code id}, {@code verse_key}, {@code text}
     * @param ayahs    our ayah ids by verse key
     */
    private void upsert(int resource, JsonNode row, Map<String, Integer> ayahs) {
        Integer ayah = ayahs.get(row.path("verse_key").asString(""));
        check(ayah != null, "the ayah of a row of translation " + resource);
        jdbc.update("insert into translation_text (translation_id, source_record_id, ayah_id, text, synced_at) "
                + "values (?, ?, ?, ?, ?) on conflict (translation_id, source_record_id) do update set "
                + "ayah_id = excluded.ayah_id, text = excluded.text, synced_at = excluded.synced_at, updated_at = now()",
                resource, row.path("id").asInt(), ayah, row.path("text").asString(""), Timestamp.from(clock.instant()));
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
     * Stops the run when a condition does not hold.
     *
     * @param condition what must be true
     * @param what      what was checked
     */
    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("Translation sync stopped — check failed: " + what);
        }
    }
}
