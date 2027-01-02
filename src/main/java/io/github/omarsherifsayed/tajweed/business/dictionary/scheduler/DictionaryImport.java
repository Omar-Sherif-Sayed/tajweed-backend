package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import io.github.omarsherifsayed.tajweed.business.dictionary.client.DictionaryFileClient;
import io.github.omarsherifsayed.tajweed.business.dictionary.search.DictionaryWords;
import io.github.omarsherifsayed.tajweed.business.source.entity.ContentSync;
import io.github.omarsherifsayed.tajweed.business.source.repository.ContentSyncRepository;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the books of {@link DictionaryManifest} into the database: each file after its SHA-256, each book after its
 * counts, and a book's rows replaced in one transaction, so that a book is whole or absent. The text of an entry is
 * kept as the file has it; only the search words beside it are tidied ({@link DictionaryWords}).
 *
 * <p>What {@link DictionaryHiding} names never reaches the database: an entry is left out, a passage gives its place to the phrase
 * that says so, and a book that waits is absent.
 *
 * <p>A book already whole is not read again, unless the commit of the files, the way words are indexed or what is hidden of it changed.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DictionaryImport {

    /** The code of this import in {@code content_sync}. */
    public static final String CODE = "DICTIONARIES";

    /** The books that were taken out of the application: a database that still holds one loses it. */
    private static final List<String> GONE = List.of("muhit");

    /** How many rows are written at a time. */
    private static final int BATCH = 500;

    /** Reads the files. */
    private final DictionaryFileClient client;

    /** Writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces a book in one transaction. */
    private final TransactionTemplate transaction;

    /** Records the runs. */
    private final ContentSyncRepository contentSyncRepository;

    /** The time. */
    private final Clock clock;

    /** Reads the entries. */
    private final JsonMapper json = JsonMapper.builder().build();

    /**
     * One entry, checked and ready to be written.
     *
     * @param number       its number in the source
     * @param head         its title; the first word of its text where the source gives none
     * @param text         its text, unchanged
     * @param volume       the volume
     * @param page         the page, or {@code null} where the source does not give it
     * @param chapter      the chapter
     * @param section      whether it is a chapter's introduction and not a word
     * @param rootInferred whether its root was worked out by the project and not written in the book
     * @param roots        its roots
     */
    private record Entry(int number, String head, String text, int volume, Integer page, String chapter, boolean section,
                         boolean rootInferred, Set<String> roots) {
    }

    /**
     * Takes out the books that left the application and those that wait, at every start, whether the books are read then or not. The
     * books after one that leaves move up by one place, as they stand in the list.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        takeOut(Stream.concat(GONE.stream(), DictionaryHiding.read().waiting().stream()).toList());
    }

    /**
     * Takes books out of the database.
     *
     * @param codes their codes
     */
    private void takeOut(List<String> codes) {
        for (String code : codes) {
            for (int position : jdbc.queryForList("select position from dictionary where code = ?", Integer.class, code)) {
                transaction.executeWithoutResult(status -> {
                    jdbc.update("delete from dictionary where code = ?", code);
                    jdbc.queryForList("select pk_id from dictionary where position > ? order by position", Integer.class, position)
                            .forEach(id -> jdbc.update("update dictionary set position = position - 1 where pk_id = ?", id));
                });
                log.info("Dictionary {} taken out", code);
            }
        }
    }

    /**
     * Runs the import, without what is hidden.
     *
     * @param manifest the books
     * @return how many entries were written
     */
    public int run(DictionaryManifest manifest) {
        return run(manifest, DictionaryHiding.read());
    }

    /**
     * Runs the import.
     *
     * @param manifest the books
     * @param hiding   what is not shown of them
     * @return how many entries were written
     */
    public synchronized int run(DictionaryManifest manifest, DictionaryHiding hiding) {
        ContentSync state = contentSyncRepository.findByCode(CODE).orElseGet(() -> new ContentSync(CODE));
        List<DictionaryManifest.Book> books = manifest.dictionaries().stream().filter(b -> !hiding.waiting().contains(b.code())).toList();
        String files = manifest.source().commit() + ":" + DictionaryWords.VERSION;
        String version = books.stream().map(b -> b.code() + "=" + hiding.mark(b.code())).collect(Collectors.joining(",", files + ";", ""));
        Set<String> marks = marks(state.getSyncToken(), files, books);
        state.start(clock.instant());
        state = contentSyncRepository.save(state);
        int written = 0;
        try {
            takeOut(hiding.waiting());
            for (int i = 0; i < books.size(); i++) {
                DictionaryManifest.Book book = books.get(i);
                if (!marks.contains(book.code() + "=" + hiding.mark(book.code())) || !isWhole(book, hiding)) {
                    written += replace(book, i + 1, manifest.source().commit(), hiding);
                }
            }
            state.succeed(written, version, clock.instant());
            log.info("Dictionary import finished: {} entries written", written);
        } catch (RuntimeException e) {
            state.fail(written, e.getMessage(), clock.instant());
            log.warn("Dictionary import stopped after {} entries: {}", written, e.getMessage());
        }
        contentSyncRepository.save(state);
        return written;
    }

    /**
     * What was hidden of each book when it was read last.
     *
     * @param token what the last import kept, or {@code null}
     * @param files the files it must have read
     * @param books the books
     * @return each book's code with its mark; none when other files were read. An import older than the marks hid nothing
     */
    private static Set<String> marks(String token, String files, List<DictionaryManifest.Book> books) {
        if (files.equals(token)) {
            return books.stream().map(b -> b.code() + "=" + DictionaryHiding.none().mark(b.code())).collect(Collectors.toSet());
        }
        return token == null || !token.startsWith(files + ";") ? Set.of() : Set.of(token.substring(files.length() + 1).split(","));
    }

    /**
     * Whether a book is in the database with all its entries.
     *
     * @param book   the book
     * @param hiding what is not shown of it
     * @return {@code true} when nothing is missing
     */
    private boolean isWhole(DictionaryManifest.Book book, DictionaryHiding hiding) {
        Integer count = jdbc.queryForObject("select count(*) from dictionary_entry e join dictionary d "
                + "on d.pk_id = e.dictionary_id where d.code = ?", Integer.class, book.code());
        return count != null && count == book.entryCount() - hiding.entriesOf(book.code()).size();
    }

    /**
     * Reads a book, checks it, and puts it in the place of its old rows.
     *
     * @param book     the book
     * @param position its place among the books
     * @param commit   the commit its files are read at
     * @param hiding   what is not shown of it
     * @return the entries written
     */
    private int replace(DictionaryManifest.Book book, int position, String commit, DictionaryHiding hiding) {
        List<Integer> hidden = hiding.entriesOf(book.code());
        List<Entry> entries = read(book, commit).stream().filter(e -> !hidden.contains(e.number())).toList();
        check(entries.size() == book.entryCount() - hidden.size(), "the hidden entries of " + book.code());
        transaction.executeWithoutResult(status -> {
            jdbc.update("delete from dictionary where code = ?", book.code());
            Integer id = jdbc.queryForObject("insert into dictionary (code, category, title, author, death_year_hijri, edition, "
                    + "publisher, source_url, entry_count, position) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) returning pk_id",
                    Integer.class, book.code(), book.category().name(), book.title(), book.author(), book.deathYearHijri(), book.edition(),
                    book.publisher(), book.sourceUrl(), entries.size(), position);
            List<Object[]> rows = new ArrayList<>(entries.size());
            List<Object[]> roots = new ArrayList<>();
            for (int i = 0; i < entries.size(); i++) {
                Entry e = entries.get(i);
                rows.add(new Object[] {id, e.number(), i + 1, e.head(), hiding.apply(book.code(), e.number(), e.text(), DictionaryHiding.PHRASE),
                    e.volume(), e.page(), e.chapter(), e.section(), e.rootInferred(),
                    DictionaryWords.vector(e.section() ? "" : e.head(), hiding.apply(book.code(), e.number(), e.text(), " "))});
                e.roots().forEach(r -> roots.add(new Object[] {r, id, e.number()}));
            }
            jdbc.batchUpdate("insert into dictionary_entry (dictionary_id, source_number, position, head, text, volume, "
                    + "page, chapter, is_section, root_inferred, search_vector) "
                    + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::tsvector)", rows, BATCH, (ps, row) -> {
                        for (int c = 0; c < row.length; c++) {
                            ps.setObject(c + 1, row[c]);
                        }
                    });
            jdbc.batchUpdate("insert into dictionary_entry_root (root, entry_id) select ?, pk_id from dictionary_entry "
                    + "where dictionary_id = ? and source_number = ?", roots);
        });
        log.info("Dictionary {} kept: {} entries", book.code(), entries.size());
        return entries.size();
    }

    /**
     * Reads the files of a book and checks each one: its SHA-256, its count, a number and a volume for every entry, and
     * no number twice. An entry whose text is empty in the source is left out; one without a title takes the first word of
     * its text.
     *
     * @param book   the book
     * @param commit the commit its files are read at
     * @return its entries, in the book's order
     */
    private List<Entry> read(DictionaryManifest.Book book, String commit) {
        List<Entry> entries = new ArrayList<>(book.entryCount());
        Set<Integer> numbers = new HashSet<>();
        for (DictionaryManifest.BookFile file : book.files()) {
            byte[] bytes = client.file(commit, book.code(), file.name());
            check(bytes != null && sha256(bytes).equals(file.sha256()), "the checksum of " + file.path());
            JsonNode list = json.readTree(bytes);
            check(list.size() == file.entries(), "the entries of " + file.path() + ": " + list.size());
            for (JsonNode n : list) {
                String id = n.path("id").asString("");
                check(id.matches(book.code() + "-\\d+"), "the number «" + id + "» in " + file.path());
                int number = Integer.parseInt(id.substring(book.code().length() + 1));
                check(numbers.add(number), "one entry for the number " + id);
                String text = n.path("text").asString("");
                if (text.isBlank()) {
                    log.info("Dictionary {}: entry {} has no text in the source, left out", book.code(), number);
                    continue;
                }
                String head = n.path("head").asString("");
                JsonNode page = n.path("page");
                check(n.path("vol").isInt() && (page.isInt() || page.isMissingNode() || page.isNull()), "the entry " + id);
                entries.add(new Entry(number, head.isBlank() ? text.strip().split("\\s+", 2)[0] : head, text,
                        n.path("vol").asInt(), page.isInt() ? page.asInt() : null,
                        n.path("chapter").asString(""), n.path("section").asBoolean(false),
                        n.path("root_inferred").asBoolean(false), roots(n)));
            }
        }
        check(entries.size() == book.entryCount(), book.code() + ": " + entries.size() + " entries");
        return entries;
    }

    /**
     * The roots of an entry: its own, the other form the project gives it, and the further ones.
     *
     * @param n the entry
     * @return the roots, without repetition
     */
    private static Set<String> roots(JsonNode n) {
        Set<String> roots = new LinkedHashSet<>();
        roots.add(n.path("root").asString(""));
        roots.add(n.path("root_alt").asString(""));
        n.path("root_also").forEach(r -> roots.add(r.asString("")));
        roots.remove("");
        return roots;
    }

    /**
     * A file's checksum.
     *
     * @param bytes the file
     * @return its SHA-256 in lower-case hex
     */
    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is part of every JDK", e);
        }
    }

    /**
     * Stops the import when a condition does not hold.
     *
     * @param condition what must be true
     * @param what      what was checked
     */
    static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("check failed: " + what);
        }
    }
}
