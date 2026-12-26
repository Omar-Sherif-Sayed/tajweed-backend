package io.github.omarsherifsayed.tajweed.business.hadith.scheduler;

import io.github.omarsherifsayed.tajweed.business.hadith.client.SunnahComClient;
import io.github.omarsherifsayed.tajweed.business.source.entity.ContentSync;
import io.github.omarsherifsayed.tajweed.business.source.repository.ContentSyncRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fetches sunnah.com's hadith collections into the database and keeps them fresh — their terms (2026-12-07) require
 * our own copy, refreshed at least monthly; the author (2026-12-07): every collection the API has, with every language
 * it gives.
 *
 * <ol>
 *   <li>the collections, with their titles; a collection no longer listed is removed — only when the new list holds at
 *       least 90 % of what is stored, so a broken answer never deletes content;</li>
 *   <li>for every collection not fetched within {@code refreshAfter}: its books (the same 90 % rule), then every book
 *       not fetched within {@code refreshAfter}: its chapters and its hadiths, page by page, each text and every grade
 *       exactly as received. A book is marked fetched only when all its pages are stored, so a stopped run goes on
 *       from the first book not done.</li>
 * </ol>
 * One request at a time, {@code delay} apart (four a second), and at most {@code dailyRequests} a day (UTC): the day's
 * count is kept in {@code content_sync.sync_token} as {@code requests:<date>:<count>}. When the day's requests are used
 * (or the API answers 429), the run is {@code PAUSED} and the next day's run goes on. Without a key nothing is called.
 */
@Slf4j
@Component
public class SunnahComSync {

    /** The code of this sync in {@code content_sync}. */
    public static final String CODE = "SUNNAH_COM";

    /** The API's largest page. */
    private static final int LIMIT = 100;

    /** The share of the stored rows a new list must hold before the missing ones are removed. */
    private static final double MIN_LIST_SHARE = 0.9;

    /** The most pages one list may have — a guard against an answer whose {@code next} never ends. */
    private static final int MAX_PAGES = 1000;

    /** The longest number of a hadith kept: some are lists ({@code 4294, 4295, 4296, 4297, 4298}). */
    private static final int NUMBER_LENGTH = 100;

    /** The longest language code kept. */
    private static final int LANGUAGE_LENGTH = 5;

    /** The prefix of the day's count in {@code sync_token}. */
    private static final String COUNT_PREFIX = "requests:";

    /** sunnah.com's API. */
    private final SunnahComClient client;

    /** Writes the rows. */
    private final JdbcTemplate jdbc;

    /** Records the run. */
    private final ContentSyncRepository contentSyncRepository;

    /** The key, the pause, the daily limit and the refresh age. */
    private final SunnahComProperties properties;

    /** The time (a fixed clock in tests). */
    private final Clock clock;

    /** Reads the answers. */
    private final JsonMapper json = JsonMapper.builder().build();

    /** Today's date (UTC) of the count, during a run. */
    private LocalDate countDay;

    /** The requests made on {@link #countDay}, during a run. */
    private int countUsed;

    /**
     * Creates the sync.
     *
     * @param client                sunnah.com's API
     * @param jdbc                  the database
     * @param contentSyncRepository the runs' state
     * @param properties            the settings
     * @param clock                 the time
     */
    public SunnahComSync(SunnahComClient client, JdbcTemplate jdbc, ContentSyncRepository contentSyncRepository,
                         SunnahComProperties properties, Clock clock) {
        this.client = client;
        this.jdbc = jdbc;
        this.contentSyncRepository = contentSyncRepository;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Whether a sync is due: a key is set, today's requests are not used up, and the last run did not finish or its
     * success is older than {@code refreshAfter}.
     *
     * @return {@code true} when it should run
     */
    public boolean isDue() {
        if (!properties.hasKey()) {
            return false;
        }
        return contentSyncRepository.findByCode(CODE)
                .map(s -> usedToday(s.getSyncToken()) < properties.dailyRequests()
                        && (s.getLastSuccessAt() == null || !ContentSync.OK.equals(s.getStatus())
                        || s.getLastSuccessAt().isBefore(clock.instant().minus(properties.refreshAfter()))))
                .orElse(true);
    }

    /**
     * Runs one sync, as far as today's requests allow.
     *
     * @return how many hadiths were written
     */
    public synchronized int run() {
        if (!properties.hasKey()) {
            log.info("sunnah.com sync skipped: SUNNAH_API_KEY is not set");
            return 0;
        }
        ContentSync state = contentSyncRepository.findByCode(CODE).orElseGet(() -> new ContentSync(CODE));
        countDay = today();
        countUsed = usedToday(state.getSyncToken());
        if (countUsed >= properties.dailyRequests()) {
            return 0;
        }
        state.start(clock.instant());
        state = contentSyncRepository.save(state);
        int written = 0;
        int[] progress = {0};
        try {
            Instant staleBefore = clock.instant().minus(properties.refreshAfter());
            syncCollections();
            for (Map<String, Object> c : jdbc.queryForList("select pk_id, name, has_chapters from sunnah_collection "
                    + "where fetched_at is null or fetched_at < ? order by position", Timestamp.from(staleBefore))) {
                written += syncCollection((Integer) c.get("pk_id"), (String) c.get("name"),
                        (Boolean) c.get("has_chapters"), staleBefore, progress);
            }
            state.succeed(written, token(), clock.instant());
            log.info("sunnah.com sync finished: {} hadiths written, {} requests today", written, countUsed);
        } catch (DailyLimitReached e) {
            written = progress[0];
            state.pause(written, token(), "daily limit reached (" + countUsed + " requests) — goes on the next day",
                    clock.instant());
            log.info("sunnah.com sync paused at the daily limit after {} hadiths ({} requests)", written, countUsed);
        } catch (RuntimeException e) {
            written = progress[0];
            state.fail(written, e.toString(), clock.instant());
            state.remember(token());
            log.warn("sunnah.com sync stopped after {} hadiths: {}", written, e.toString());
        }
        contentSyncRepository.save(state);
        return written;
    }

    /**
     * The collections and their titles; the ones no longer listed are removed.
     */
    private void syncCollections() {
        List<JsonNode> list = allPages(page -> client.collections(LIMIT, page));
        check(!list.isEmpty(), "sunnah.com lists collections");
        Set<String> names = new HashSet<>();
        int position = 0;
        for (JsonNode c : list) {
            String name = text(c, "name");
            check(name != null && name.length() <= 40, "a collection's name");
            if (!names.add(name)) {
                continue;
            }
            Integer id = jdbc.queryForObject("insert into sunnah_collection (name, position, has_books, has_chapters, "
                    + "total_hadith, total_available_hadith) values (?, ?, ?, ?, ?, ?) on conflict (name) do update set "
                    + "position = excluded.position, has_books = excluded.has_books, has_chapters = excluded.has_chapters, "
                    + "total_hadith = excluded.total_hadith, total_available_hadith = excluded.total_available_hadith, "
                    + "updated_at = now() returning pk_id", Integer.class, name, position++,
                    flag(c, "hasBooks", true), flag(c, "hasChapters", false), number(c, "totalHadith"),
                    number(c, "totalAvailableHadith"));
            for (JsonNode t : c.path("collection")) {
                String language = language(t);
                String title = text(t, "title");
                if (language != null && title != null) {
                    jdbc.update("insert into sunnah_collection_text (collection_id, language, title, short_intro) "
                            + "values (?, ?, ?, ?) on conflict (collection_id, language) do update set title = "
                            + "excluded.title, short_intro = excluded.short_intro, updated_at = now()",
                            id, language, title, text(t, "shortIntro"));
                }
            }
        }
        removeUnlisted("sunnah_collection", "name", "", names, "collections");
    }

    /**
     * One collection: its books, then every book not fetched within the refresh age.
     *
     * @param collectionId the collection's row
     * @param name         its name
     * @param hasChapters  whether its books have chapters
     * @param staleBefore  books fetched before this are fetched again
     * @param progress     the hadiths written so far in this run, kept current for a stop
     * @return how many hadiths were written
     */
    private int syncCollection(int collectionId, String name, boolean hasChapters, Instant staleBefore, int[] progress) {
        List<JsonNode> list = allPagesOrNone(page -> client.books(name, LIMIT, page), "books of " + name);
        Set<String> numbers = new HashSet<>();
        int position = 0;
        for (JsonNode b : list) {
            String number = text(b, "bookNumber");
            check(number != null && number.length() <= 20, "a book's number in " + name);
            if (!numbers.add(number)) {
                continue;
            }
            Integer id = jdbc.queryForObject("insert into sunnah_book (collection_id, book_number, position, "
                    + "hadith_start_number, hadith_end_number, number_of_hadith) values (?, ?, ?, ?, ?, ?) "
                    + "on conflict (collection_id, book_number) do update set position = excluded.position, "
                    + "hadith_start_number = excluded.hadith_start_number, hadith_end_number = excluded.hadith_end_number, "
                    + "number_of_hadith = excluded.number_of_hadith, updated_at = now() returning pk_id", Integer.class,
                    collectionId, number, position++, number(b, "hadithStartNumber"), number(b, "hadithEndNumber"),
                    number(b, "numberOfHadith"));
            for (JsonNode t : b.path("book")) {
                String language = language(t);
                String bookName = text(t, "name");
                if (language != null && bookName != null) {
                    jdbc.update("insert into sunnah_book_text (book_id, language, name) values (?, ?, ?) "
                            + "on conflict (book_id, language) do update set name = excluded.name, updated_at = now()",
                            id, language, bookName);
                }
            }
        }
        removeUnlisted("sunnah_book", "book_number", " and collection_id = " + collectionId, numbers,
                "books of " + name);
        int written = 0;
        for (Map<String, Object> b : jdbc.queryForList("select pk_id, book_number, number_of_hadith from sunnah_book "
                + "where collection_id = ? "
                + "and (fetched_at is null or fetched_at < ?) order by position", collectionId, Timestamp.from(staleBefore))) {
            int n = syncBook(collectionId, name, (Integer) b.get("pk_id"), (String) b.get("book_number"), hasChapters,
                    (Integer) b.get("number_of_hadith"));
            jdbc.update("update sunnah_book set fetched_at = ?, updated_at = now() where pk_id = ?",
                    Timestamp.from(clock.instant()), b.get("pk_id"));
            written += n;
            progress[0] += n;
        }
        jdbc.update("update sunnah_collection set fetched_at = ?, updated_at = now() where pk_id = ?",
                Timestamp.from(clock.instant()), collectionId);
        return written;
    }

    /**
     * One book: its chapters (when the collection has them) and all its hadiths; the ones no longer listed are removed.
     * Hadiths of the book with the same number are all kept, told apart by {@code occurrence}. An empty list for a book
     * that has hadiths is asked for once more (it was answered so once, 2026-12-07).
     *
     * @param collectionId the collection's row
     * @param name         the collection's name
     * @param bookId       the book's row
     * @param bookNumber   the book's number
     * @param hasChapters  whether the collection has chapters
     * @param expected     the hadiths sunnah.com counts in the book, or {@code null}
     * @return how many hadiths were written
     */
    private int syncBook(int collectionId, String name, int bookId, String bookNumber, boolean hasChapters,
                         Integer expected) {
        Map<String, Integer> chapters = new HashMap<>();
        if (hasChapters) {
            int position = 0;
            for (JsonNode c : allPagesOrNone(page -> client.chapters(name, bookNumber, LIMIT, page),
                    "chapters of " + name + " " + bookNumber)) {
                String key = text(c, "chapterId");
                if (key == null || key.length() > 20 || chapters.containsKey(key)) {
                    continue;
                }
                Integer id = jdbc.queryForObject("insert into sunnah_chapter (book_id, chapter_key, position) "
                        + "values (?, ?, ?) on conflict (book_id, chapter_key) do update set position = excluded.position, "
                        + "updated_at = now() returning pk_id", Integer.class, bookId, key, position++);
                chapters.put(key, id);
                for (JsonNode t : c.path("chapter")) {
                    String language = language(t);
                    if (language != null) {
                        jdbc.update("insert into sunnah_chapter_text (chapter_id, language, chapter_number, chapter_title, "
                                + "intro, ending) values (?, ?, ?, ?, ?, ?) on conflict (chapter_id, language) do update "
                                + "set chapter_number = excluded.chapter_number, chapter_title = excluded.chapter_title, "
                                + "intro = excluded.intro, ending = excluded.ending, updated_at = now()", id, language,
                                shortText(t, "chapterNumber"), text(t, "chapterTitle"), text(t, "intro"),
                                text(t, "ending"));
                    }
                }
            }
            if (!chapters.isEmpty()) {
                removeUnlisted("sunnah_chapter", "chapter_key", " and book_id = " + bookId, chapters.keySet(),
                        "chapters of " + name + " " + bookNumber);
            }
        }
        List<JsonNode> list = allPages(page -> client.hadiths(name, bookNumber, LIMIT, page));
        if (list.isEmpty() && expected != null && expected > 0) {
            list = allPages(page -> client.hadiths(name, bookNumber, LIMIT, page));
        }
        Map<String, Integer> occurrences = new HashMap<>();
        Set<String> listed = new HashSet<>();
        Timestamp now = Timestamp.from(clock.instant());
        int position = 0;
        for (JsonNode h : list) {
            String number = text(h, "hadithNumber");
            if (number == null) {
                number = "";
            }
            if (number.length() > NUMBER_LENGTH) {
                log.warn("sunnah.com {} {} hadith {} refused: its number is too long", name, bookNumber, number);
                continue;
            }
            List<JsonNode> texts = new ArrayList<>();
            for (JsonNode t : h.path("hadith")) {
                if (language(t) != null && text(t, "body") != null) {
                    texts.add(t);
                }
            }
            if (texts.isEmpty()) {
                log.warn("sunnah.com {} {} hadith {} refused: no text", name, bookNumber, number);
                continue;
            }
            int occurrence = occurrences.merge(number, 1, Integer::sum);
            listed.add(number + "#" + occurrence);
            String chapterKey = text(h, "chapterId");
            Integer hadithId = jdbc.queryForObject("insert into sunnah_hadith (collection_id, book_id, chapter_id, "
                    + "hadith_number, occurrence, position, fetched_at) values (?, ?, ?, ?, ?, ?, ?) "
                    + "on conflict (book_id, hadith_number, occurrence) do update set "
                    + "chapter_id = excluded.chapter_id, position = excluded.position, "
                    + "fetched_at = excluded.fetched_at, updated_at = now() returning pk_id", Integer.class,
                    collectionId, bookId, chapterKey == null ? null : chapters.get(chapterKey), number, occurrence,
                    position++, now);
            for (JsonNode t : texts) {
                Integer textId = jdbc.queryForObject("insert into sunnah_hadith_text (hadith_id, language, urn, "
                        + "chapter_number, chapter_title, body, sha256) values (?, ?, ?, ?, ?, ?, ?) "
                        + "on conflict (hadith_id, language) do update set urn = excluded.urn, chapter_number = "
                        + "excluded.chapter_number, chapter_title = excluded.chapter_title, body = excluded.body, "
                        + "sha256 = excluded.sha256, updated_at = now() returning pk_id", Integer.class, hadithId,
                        language(t), number(t, "urn"), shortText(t, "chapterNumber"), text(t, "chapterTitle"),
                        t.get("body").asString(), sha256(t.toString()));
                jdbc.update("delete from sunnah_hadith_grade where hadith_text_id = ?", textId);
                int g = 0;
                for (JsonNode grade : t.path("grades")) {
                    String value = text(grade, "grade");
                    if (value != null) {
                        jdbc.update("insert into sunnah_hadith_grade (hadith_text_id, position, graded_by, grade) "
                                + "values (?, ?, ?, ?)", textId, g++, text(grade, "graded_by"), value);
                    }
                }
            }
        }
        removeUnlisted("sunnah_hadith", "hadith_number || '#' || occurrence", " and book_id = " + bookId, listed,
                "hadiths of " + name + " " + bookNumber);
        if (expected != null && listed.size() < expected) {
            log.warn("sunnah.com {} {}: {} hadiths stored of the {} it counts", name, bookNumber, listed.size(), expected);
        }
        return listed.size();
    }

    /**
     * Removes the rows of a list that the provider no longer gives — only when the new list holds at least 90 % of what
     * is stored.
     *
     * @param table  the table
     * @param column the column (or a fixed expression) of the provider's key
     * @param scope  an extra condition on a fixed id ({@code " and book_id = 7"}), or empty
     * @param listed the keys listed now
     * @param what   what the list is, for the message
     */
    private void removeUnlisted(String table, String column, String scope, Set<String> listed, String what) {
        List<String> stored = jdbc.queryForList("select " + column + " from " + table + " where true" + scope,
                String.class);
        check(listed.size() >= stored.size() * MIN_LIST_SHARE, "sunnah.com's list of " + what + " holds "
                + listed.size() + ", fewer than 90 % of the " + stored.size() + " stored");
        int removed = 0;
        for (String key : stored) {
            if (!listed.contains(key)) {
                removed += jdbc.update("delete from " + table + " where " + column + " = ?" + scope, key);
            }
        }
        if (removed > 0) {
            log.info("sunnah.com: {} {} no longer listed were removed", removed, what);
        }
    }

    /**
     * Every item of a paged list.
     *
     * @param page asks for one page, from 1
     * @return the items, in the order received
     */
    private List<JsonNode> allPages(IntFunction<String> page) {
        List<JsonNode> items = new ArrayList<>();
        int next = 1;
        for (int pages = 0; pages < MAX_PAGES; pages++) {
            int current = next;
            JsonNode answer = request(() -> page.apply(current));
            for (JsonNode item : answer.path("data")) {
                items.add(item);
            }
            JsonNode following = answer.get("next");
            if (following == null || following.isNull() || following.asInt() <= current) {
                return items;
            }
            next = following.asInt();
        }
        throw new IllegalStateException("sunnah.com sync stopped — a list has more than " + MAX_PAGES + " pages");
    }

    /**
     * Every item of a paged list, or none when the API answers {@code 404} (a collection without books, a book without
     * chapters).
     *
     * @param page asks for one page, from 1
     * @param what what the list is, for the log
     * @return the items, in the order received
     */
    private List<JsonNode> allPagesOrNone(IntFunction<String> page, String what) {
        try {
            return allPages(page);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                log.info("sunnah.com has no {} (404)", what);
                return List.of();
            }
            throw e;
        }
    }

    /**
     * One request: counted against the day's limit, after the pause between requests.
     *
     * @param call the request
     * @return the answer's JSON
     */
    private JsonNode request(Supplier<String> call) {
        if (!today().equals(countDay)) {
            countDay = today();
            countUsed = 0;
        }
        if (countUsed >= properties.dailyRequests()) {
            throw new DailyLimitReached();
        }
        countUsed++;
        pause();
        String body;
        try {
            body = call.get();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
                countUsed = properties.dailyRequests();
                throw new DailyLimitReached();
            }
            throw e;
        }
        check(body != null && !body.isBlank(), "a non-empty answer from sunnah.com");
        return json.readTree(body);
    }

    /**
     * Waits {@code delay}, so that sunnah.com receives at most four requests a second.
     */
    private void pause() {
        if (properties.delay().isZero()) {
            return;
        }
        try {
            Thread.sleep(properties.delay());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("sunnah.com sync interrupted", e);
        }
    }

    /**
     * Today, in UTC — the day of sunnah.com's daily limit.
     *
     * @return the date
     */
    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    /**
     * The day's count to keep in {@code sync_token}.
     *
     * @return {@code requests:<date>:<count>}
     */
    private String token() {
        return COUNT_PREFIX + countDay + ":" + countUsed;
    }

    /**
     * The requests already made today, read from a kept {@code sync_token}.
     *
     * @param token the kept token, or {@code null}
     * @return today's count, or 0 when the token is of another day
     */
    int usedToday(String token) {
        if (token == null || !token.startsWith(COUNT_PREFIX)) {
            return 0;
        }
        String[] parts = token.substring(COUNT_PREFIX.length()).split(":");
        if (parts.length != 2 || !parts[0].equals(today().toString())) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * A text field as received, or {@code null} when it is missing or blank.
     *
     * @param node  the object
     * @param field the field
     * @return its value
     */
    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() || v.asString().isBlank() ? null : v.asString();
    }

    /**
     * A short text field (a number written as text), or {@code null} when it is missing, blank or too long.
     *
     * @param node  the object
     * @param field the field
     * @return its value
     */
    private static String shortText(JsonNode node, String field) {
        String v = text(node, field);
        return v == null || v.length() > 20 ? null : v;
    }

    /**
     * Reads a yes / no field. sunnah.com writes them as the text {@code "yes"} or {@code "no"} (read on 2026-12-07);
     * a JSON boolean or {@code "true"} / {@code "false"} is read too.
     *
     * @param node         the object
     * @param field        the field's name
     * @param defaultValue the value when the field is missing or unreadable
     * @return the field's value
     */
    static boolean flag(JsonNode node, String field, boolean defaultValue) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return defaultValue;
        }
        if (v.isBoolean()) {
            return v.asBoolean();
        }
        return switch (v.asString().strip().toLowerCase(java.util.Locale.ROOT)) {
            case "yes", "true", "1" -> true;
            case "no", "false", "0" -> false;
            default -> defaultValue;
        };
    }

    /**
     * A whole-number field, or {@code null}.
     *
     * @param node  the object
     * @param field the field
     * @return its value
     */
    private static Integer number(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        if (v.isNumber()) {
            return v.asInt();
        }
        try {
            return Integer.parseInt(v.asString().strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * The language of a language-specific item, or {@code null} when it is missing or too long.
     *
     * @param item the item
     * @return its code
     */
    private static String language(JsonNode item) {
        String language = text(item, "lang");
        return language == null || language.length() > LANGUAGE_LENGTH ? null : language;
    }

    /**
     * The SHA-256 of a text item.
     *
     * @param body the item's JSON
     * @return 64 hexadecimal digits
     */
    private static String sha256(String body) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(body.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    /**
     * Stops the run when a condition does not hold.
     *
     * @param condition what must be true
     * @param what      what was checked
     */
    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("sunnah.com sync stopped — check failed: " + what);
        }
    }

    /** The day's requests are used: the run pauses until the next day. */
    private static final class DailyLimitReached extends RuntimeException {

        /** Serialisation version. */
        private static final long serialVersionUID = 1L;

        /**
         * Creates the signal.
         */
        DailyLimitReached() {
            super("sunnah.com daily limit reached", null, false, false);
        }
    }
}
