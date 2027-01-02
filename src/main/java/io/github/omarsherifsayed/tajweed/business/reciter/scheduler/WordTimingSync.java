package io.github.omarsherifsayed.tajweed.business.reciter.scheduler;

import io.github.omarsherifsayed.tajweed.business.source.client.QuranFoundationClient;
import io.github.omarsherifsayed.tajweed.business.source.client.QuranFoundationException;
import io.github.omarsherifsayed.tajweed.business.source.client.QuranFoundationProperties;
import io.github.omarsherifsayed.tajweed.business.source.entity.ContentSync;
import io.github.omarsherifsayed.tajweed.business.source.repository.ContentSyncRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Keeps the times of the words of three recitations in {@code ayah_word_timing}, through the Quran Foundation's Content Sync (resource
 * {@code recitations:<ids>}, their only permitted way to keep a copy): al-Husary teaching, al-Minshawi and Abdul Basit murattal. Each is the very
 * recording whose files of one ayah we play already, so a time is a place in that file. The times are those of quran-align (Collin Fair, CC BY 4.0),
 * some corrected by the Quran Foundation: a page that uses them names both.
 *
 * <p>The times were made by a machine. An ayah is stored only when every word of our text has its own time and the times follow each other; any
 * other ayah has no row, and a client plays it whole. A snapshot with fewer than {@value #LEAST} good ayahs is refused, and the stored rows stay.
 * A change names a record that our table does not keep, so a deleted record starts the sync again from a bootstrap.
 */
@Slf4j
@Component
public class WordTimingSync {

    /** The code of this sync in {@code content_sync}. */
    public static final String CODE = "QF_WORD_TIMINGS";

    /** The recitations of the Quran Foundation, each with the id of ours. */
    private static final Map<Integer, Integer> RECITATIONS = new TreeMap<>(Map.of(2, 10, 9, 1, 12, 30));

    /** The least ayahs of 6,236 that must be good in a recitation (6,180 and more on 2027-01-02). */
    private static final int LEAST = 6000;

    /** A letter: a piece of the text without one is a sign of stopping, not a word. */
    private static final Pattern LETTER = Pattern.compile("[\\u0621-\\u064A\\u0671]");

    /** The Quran Foundation's API. */
    private final QuranFoundationClient client;

    /** The settings. */
    private final QuranFoundationProperties properties;

    /** Writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces a recitation's rows in one transaction. */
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
    public WordTimingSync(QuranFoundationClient client, QuranFoundationProperties properties, JdbcTemplate jdbc,
                          TransactionTemplate transaction, ContentSyncRepository contentSyncRepository, Clock clock) {
        this.client = client;
        this.properties = properties;
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.contentSyncRepository = contentSyncRepository;
        this.clock = clock;
    }

    /**
     * A word's time.
     *
     * @param surah the surah
     * @param ayah  the ayah's number in it
     * @param word  the word, from 1
     * @param start when it starts in the ayah's file, in milliseconds
     * @param end   when it ends
     */
    private record WordTime(int surah, int ayah, int word, int start, int end) {
    }

    /**
     * Whether a sync is due: the credentials are set, and the last sync never finished or is older than {@code refreshAfter}.
     *
     * @return {@code true} when it should run
     */
    public boolean isDue() {
        return properties.hasCredentials() && contentSyncRepository.findByCode(CODE)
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
            log.info("Word timings off: QF_CLIENT_ID and QF_CLIENT_SECRET are not set");
            return 0;
        }
        ContentSync state = contentSyncRepository.findByCode(CODE).orElseGet(() -> new ContentSync(CODE));
        state.start(clock.instant());
        state = contentSyncRepository.save(state);
        int[] written = {0};
        try {
            String token;
            try {
                token = syncChanges(state.getSyncToken(), written);
            } catch (QuranFoundationException e) {
                if (!e.asksForBootstrap()) {
                    throw e;
                }
                log.info("Content Sync asked to start again ({}): bootstrap", e.getType());
                token = syncChanges(null, written);
            }
            state.succeed(written[0], token, clock.instant());
            log.info("Word timings finished: {} written", written[0]);
        } catch (RuntimeException e) {
            state.fail(written[0], e.getMessage(), clock.instant());
            log.warn("Word timings stopped after {}: {}", written[0], e.getMessage());
        }
        contentSyncRepository.save(state);
        return written[0];
    }

    /**
     * How many words each ayah of our text has.
     *
     * @return by the key {@code surah:ayah}
     */
    private Map<String, Integer> wordCounts() {
        Map<String, Integer> counts = new HashMap<>();
        jdbc.query("select surah_id, number_in_surah, text_uthmani, basmala_word_count from ayah", rs -> {
            counts.put(rs.getInt(1) + ":" + rs.getInt(2), words(rs.getString(3)) - rs.getInt(4));
        });
        return counts;
    }

    /**
     * Counts the words of a text.
     *
     * @param text the text of an ayah
     * @return its pieces that hold a letter
     */
    private static int words(String text) {
        return (int) Arrays.stream(text.split(" ")).filter(p -> LETTER.matcher(p).find()).count();
    }

    /**
     * Follows the sync from a token (or a bootstrap) to its end and applies every change.
     *
     * @param token   the stored token, or {@code null} for a bootstrap
     * @param written counts the rows written
     * @return the token to store
     */
    private String syncChanges(String token, int[] written) {
        String ids = RECITATIONS.keySet().stream().map(String::valueOf).collect(Collectors.joining("%2C"));
        String next = "/api/v4/resources/sync?per_page=100&resources=recitations%3A" + ids
                + (token == null ? "&bootstrap=true" : "&sync_token=" + token);
        String last = token;
        Map<String, Integer> counts = wordCounts();
        while (next != null) {
            JsonNode sync = client.get(next).path("sync");
            for (JsonNode m : sync.path("mutations")) {
                if ("ROW_DELETE".equals(m.path("type").asString()) && "audio_file".equals(m.path("record_type").asString("audio_file"))) {
                    check(token != null, "no deleted record in a bootstrap");
                    log.info("A record of recitation {} was deleted: bootstrap", m.path("resource_id").asInt());
                    return syncChanges(null, written);
                }
                apply(m, counts, written);
            }
            if (sync.path("has_more").asBoolean(false)) {
                next = sync.path("next_page_url").asString(null);
                check(next != null, "next_page_url when has_more");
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
     * @param counts  the words of each ayah, by its key
     * @param written counts the rows written
     */
    private void apply(JsonNode m, Map<String, Integer> counts, int[] written) {
        Integer recitation = RECITATIONS.get(m.path("resource_id").asInt());
        if (!"recitations".equals(m.path("resource_group").asString()) || recitation == null) {
            return;
        }
        String type = m.path("type").asString();
        switch (type) {
            case "RESOURCE_CREATE", "RESOURCE_INVALIDATE" -> {
                String url = m.path("snapshot_url").asString(null);
                if (url == null) {
                    log.warn("recitation {}: {} without a snapshot ({})", m.path("resource_id").asInt(), type,
                            m.path("unavailable_reason").asString(""));
                    return;
                }
                JsonNode snapshot = client.get(url);
                check(snapshot.path("resource_id").asInt() == m.path("resource_id").asInt(), "the snapshot of recitation " + recitation);
                written[0] += replace(recitation, snapshot.path("records"), counts);
            }
            case "RESOURCE_DELETE" -> jdbc.update("delete from ayah_word_timing where recitation_id = ?", recitation);
            case "ROW_CREATE", "ROW_UPDATE" -> {
                if (isAyahFile(m.path("data"))) {
                    List<WordTime> times = ayah(m.path("data"), counts);
                    transaction.executeWithoutResult(status -> {
                        String[] key = key(m.path("data"));
                        jdbc.update("delete from ayah_word_timing where recitation_id = ? and surah_id = ? and ayah_number = ?", recitation,
                                Integer.parseInt(key[0]), Integer.parseInt(key[1]));
                        store(recitation, times);
                    });
                    written[0] += times.size();
                }
            }
            default -> {
                // RESOURCE_UPDATE: a freshness marker only
            }
        }
    }

    /**
     * Replaces a recitation's times with its snapshot, in one transaction, after the checks of this class.
     *
     * @param recitation our recitation
     * @param records    the snapshot's records
     * @param counts     the words of each ayah, by its key
     * @return the rows written
     */
    private int replace(int recitation, JsonNode records, Map<String, Integer> counts) {
        List<WordTime> times = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int ayahs = 0;
        for (JsonNode r : records) {
            if (isAyahFile(r)) {
                check(seen.add(String.join(":", key(r))), "one file for the ayah " + r.path("verse_key").asString());
                List<WordTime> its = ayah(r, counts);
                ayahs += its.isEmpty() ? 0 : 1;
                times.addAll(its);
            }
        }
        check(ayahs >= LEAST, "at least " + LEAST + " ayahs of recitation " + recitation + ", not " + ayahs);
        transaction.executeWithoutResult(status -> {
            jdbc.update("delete from ayah_word_timing where recitation_id = ?", recitation);
            store(recitation, times);
        });
        log.info("Word timings of recitation {}: {} ayahs of 6236, {} rows", recitation, ayahs, times.size());
        return times.size();
    }

    /**
     * Whether a record is the file of an ayah; the same resource holds files of whole surahs too.
     *
     * @param row the record
     * @return {@code true} for an {@code audio_file}
     */
    private static boolean isAyahFile(JsonNode row) {
        return "audio_file".equals(row.path("record_type").asString());
    }

    /**
     * The surah and the ayah of a record.
     *
     * @param row the record
     * @return both, as written in its {@code verse_key}
     */
    private static String[] key(JsonNode row) {
        String[] key = row.path("verse_key").asString("").split(":");
        check(key.length == 2, "the ayah of the record " + row.path("id").asInt());
        return key;
    }

    /**
     * The times of an ayah, when they can be used.
     *
     * @param row    its record; {@code segments} holds for each word its place from 0, its place from 1, its start and its end
     * @param counts the words of each ayah, by its key
     * @return a time for every word, in order; nothing when one is missing, or when two do not follow each other
     */
    private static List<WordTime> ayah(JsonNode row, Map<String, Integer> counts) {
        String[] key = key(row);
        Integer count = counts.get(key[0] + ":" + key[1]);
        check(count != null, "the ayah " + key[0] + ":" + key[1]);
        List<WordTime> times = new ArrayList<>();
        int last = 0;
        for (JsonNode s : row.path("segments")) {
            int start = s.path(2).asInt(-1);
            int end = s.path(3).asInt(-1);
            if (s.size() != 4 || s.path(0).asInt(-1) != times.size() || s.path(1).asInt(-1) != times.size() + 1 || start < last || end <= start) {
                return List.of();
            }
            times.add(new WordTime(Integer.parseInt(key[0]), Integer.parseInt(key[1]), times.size() + 1, start, end));
            last = end;
        }
        return times.size() == count ? times : List.of();
    }

    /**
     * Writes times.
     *
     * @param recitation our recitation
     * @param times      the words' times
     */
    private void store(int recitation, List<WordTime> times) {
        jdbc.batchUpdate("insert into ayah_word_timing (recitation_id, surah_id, ayah_number, word, start_ms, end_ms) values (?, ?, ?, ?, ?, ?)",
                times.stream().map(t -> new Object[] {recitation, t.surah(), t.ayah(), t.word(), t.start(), t.end()}).toList());
    }

    /**
     * Stops the run when a condition does not hold.
     *
     * @param condition what must be true
     * @param what      what was checked
     */
    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("Word timings stopped — check failed: " + what);
        }
    }
}
