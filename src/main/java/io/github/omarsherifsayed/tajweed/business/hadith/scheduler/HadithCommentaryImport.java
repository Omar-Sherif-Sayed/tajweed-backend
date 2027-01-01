package io.github.omarsherifsayed.tajweed.business.hadith.scheduler;

import io.github.omarsherifsayed.tajweed.business.book.scheduler.PrivateBookProperties;
import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the scholars' commentaries on the books of hadith (F13) from the private folder {@link PrivateBookProperties#folder()} into the
 * tables of V1_10_0: Ibn Hajar's «فتح الباري» on al-Bukhari, al-Nawawi's on Muslim, al-Mubarakfuri's on at-Tirmidhi, al-Azimabadi's on
 * Abu Dawud, and al-Sindi's notes on Ibn Majah and an-Nasa'i. Beside each stands a second one: al-Suyuti's «التوشيح», «الديباج»,
 * «قوت المغتذي» and «زهر الربى», Ibn al-Qayyim's notes on Abu Dawud, and on Ibn Majah the notes of al-Suyuti, Abd al-Ghani
 * al-Mujaddidi and Fakhr al-Hasan al-Kankuhi. No line of their text is in the repository: only their counts and checksums are here.
 *
 * <p>The texts are those of the OpenITI corpus (doi.org/10.5281/zenodo.17767721, CC BY-NC-SA 4.0), from al-Maktaba al-Shamela.
 * Which hadith a passage explains was worked out from the book's own numbers and chapters, each number checked by its place and its
 * words ({@code tajweed-docs/docs/plan/hadith-explanations-plan.md}). The hadiths themselves are sunnah.com's: when they
 * are not there yet, or some were taken out and came again, the passages are joined to them at the next reading.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HadithCommentaryImport {

    /** What allows the texts to be used. */
    private static final String LICENCE = "OpenITI corpus 2025.1.9, CC BY-NC-SA 4.0";

    /** How many rows are written together. */
    private static final int BATCH = 500;

    /**
     * A commentary and what its file must hold.
     *
     * @param code       its code
     * @param file       its file's name in the folder
     * @param sha256     its file's SHA-256
     * @param collection the collection it explains
     * @param passages   its passages
     * @param links      the hadiths its passages explain, counted for each passage
     */
    record CommentaryFile(String code, String file, String sha256, String collection, int passages, int links) {
    }

    /** The commentaries. */
    static final List<CommentaryFile> BOOKS = List.of(
            new CommentaryFile("SHARH_NAWAWI", "sharh-muslim.json",
                    "8a8f0c1cb7b9427f5f90a65729f2ea5c9b624cc5cc5105a9cc30967cd81dfc8f", "muslim", 2296, 8647),
            new CommentaryFile("FATH_BARI", "sharh-bukhari.json",
                    "d22f6af53ec17b2ae0642f6aaf2e2e09a35231e76fb7e71625752f11d4a72da9", "bukhari", 8421, 12001),
            new CommentaryFile("TUHFAT_AHWADHI", "sharh-tirmidhi.json",
                    "b400f97304fa14fc98bc72edc6d78776b811d5ebf65754f04be1a5ec5120e623", "tirmidhi", 3998, 5041),
            new CommentaryFile("AWN_MABUD", "sharh-abudawud.json",
                    "87212506a88bb1d27a546792e2c6cfc2cf8abe20338b6b021332dc33649f300f", "abudawud", 4930, 5893),
            new CommentaryFile("SINDI_IBN_MAJAH", "sharh-ibnmajah.json",
                    "e25b07417ce1930a07e9b084c281faf68285491b75c60544ed11ac5a108b99e6", "ibnmajah", 3662, 3698),
            new CommentaryFile("SINDI_NASAI", "sharh-nasai.json",
                    "c80c95f12fde67659cde95b7e1d946c79b5d51627fd945e2dcda838be08dbbe4", "nasai", 2214, 2518),
            new CommentaryFile("TAWSHIH", "sharh-bukhari2.json",
                    "5bb6e6572572c41eaae34999c9437abb300061c36183674a6994300f6c5cd19a", "bukhari", 3649, 3733),
            new CommentaryFile("DIBAJ", "sharh-muslim2.json",
                    "30c2a7ad5eabeb55465dda50dfa0211061053f4b4876fa3f47bcb84df64fdf75", "muslim", 2110, 5824),
            new CommentaryFile("QUT_MUGHTADHI", "sharh-tirmidhi2.json",
                    "803b665a579d12e9df1ce7ae2dbeb8fef81920be3352982a94b8c0deeff28732", "tirmidhi", 1105, 1168),
            new CommentaryFile("TAHDHIB_SUNAN", "sharh-abudawud2.json",
                    "f73a5cc58579a03b8c682441a49f9834d71b3a6846cfe285a243870a3598313a", "abudawud", 431, 533),
            new CommentaryFile("SHURUH_IBN_MAJAH", "sharh-ibnmajah2.json",
                    "8df5f4be912847f4dd02ab81c212a1b4c2fc70d46d9805e92cd9b371afa6ae39", "ibnmajah", 2078, 2087),
            new CommentaryFile("SUYUTI_NASAI", "sharh-nasai2.json",
                    "123e21604934ddcc2b88318f6ec534c5d1b466704387ccf27b250c476b64ef3c", "nasai", 1010, 1013));

    /** The folder. */
    private final PrivateBookProperties properties;

    /** Writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces a commentary in one transaction. */
    private final TransactionTemplate transaction;

    /**
     * Reads the commentaries once the application has started, when a folder is named; asked again after sunnah.com's sync.
     */
    @Order(1)
    @EventListener(ApplicationReadyEvent.class)
    public void read() {
        if (!properties.folder().isBlank()) {
            run(Path.of(properties.folder()), BOOKS);
        }
    }

    /**
     * Reads the commentaries that are missing or whose file was corrected, and joins again those that lost a hadith. One whose
     * collection is not there waits; one that fails is left as it was and told in the log.
     *
     * @param folder the folder of the files
     * @param books  the commentaries
     */
    void run(Path folder, List<CommentaryFile> books) {
        for (CommentaryFile b : books) {
            Map<String, Integer> hadiths = hadiths(b.collection());
            boolean same = jdbc.queryForList("select sha256 from hadith_commentary where code = ?", String.class, b.code())
                    .contains(b.sha256());
            if (hadiths.isEmpty() || same && links(b.code()) == b.links()) {
                continue;
            }
            try {
                byte[] bytes = Files.readAllBytes(folder.resolve(b.file()));
                ContentFiles.check(ContentFiles.sha256(bytes).equals(b.sha256()), "checksum of " + b.file());
                JsonNode content = JsonMapper.builder().build().readTree(bytes);
                verify(b, content);
                transaction.executeWithoutResult(status -> {
                    if (!same) {
                        replace(b, content);
                    }
                    join(b, content, hadiths);
                });
                log.info("Commentary read: {}, {} of its {} links", b.code(), links(b.code()), b.links());
            } catch (Exception e) {
                log.error("The commentary {} was not read", b.code(), e);
            }
        }
    }

    /**
     * Takes a commentary out with all it holds; nothing happens when it is not there.
     *
     * @param code its code
     */
    void remove(String code) {
        jdbc.update("delete from hadith_commentary where code = ?", code);
        jdbc.update("delete from content_source where code = ?", code);
    }

    /**
     * The hadiths of a collection.
     *
     * @param collection its name
     * @return book, number and occurrence → row
     */
    private Map<String, Integer> hadiths(String collection) {
        Map<String, Integer> rows = new HashMap<>();
        jdbc.query("select b.book_number, h.hadith_number, h.occurrence, h.pk_id from sunnah_hadith h "
                + "join sunnah_book b on b.pk_id = h.book_id join sunnah_collection c on c.pk_id = h.collection_id where c.name = ?",
                rs -> {
                    rows.put(key(rs.getString(1), rs.getString(2), rs.getInt(3)), rs.getInt(4));
                }, collection);
        return rows;
    }

    /**
     * How many links a commentary has now.
     *
     * @param code its code
     * @return their number
     */
    private int links(String code) {
        return jdbc.queryForObject("select count(*) from hadith_commentary_link l join hadith_commentary_passage p "
                + "on p.pk_id = l.passage_id join hadith_commentary c on c.pk_id = p.commentary_id where c.code = ?",
                Integer.class, code);
    }

    /**
     * Checks a file before anything of it is written: its counts, its passages in order, and a hadith for each.
     *
     * @param b       what it must hold
     * @param content the file
     */
    private static void verify(CommentaryFile b, JsonNode content) {
        ContentFiles.check(b.code().equals(content.get("code").asString())
                && b.collection().equals(content.get("collection").asString()), "the code of " + b.file());
        int last = 0;
        int links = 0;
        for (JsonNode p : content.get("passages")) {
            ContentFiles.check(p.get("position").asInt() == ++last && !p.get("text").asString().isBlank()
                    && !p.get("hadiths").isEmpty(), "passage " + last + " of " + b.file());
            links += p.get("hadiths").size();
        }
        ContentFiles.check(last == b.passages() && links == b.links(), "the counts of " + b);
    }

    /**
     * Writes a commentary and its passages in place of its earlier rows, under its earlier key.
     *
     * @param b       the commentary
     * @param content its file, verified
     */
    private void replace(CommentaryFile b, JsonNode content) {
        int id = jdbc.queryForObject("select coalesce((select pk_id from hadith_commentary where code = ?), "
                + "(select coalesce(max(pk_id), 0) + 1 from hadith_commentary))", Integer.class, b.code());
        remove(b.code());
        String title = content.get("title").asString();
        String author = content.get("author").asString();
        String source = content.get("source").asString();
        jdbc.update("insert into hadith_commentary (pk_id, code, collection_id, title, author, author_died, edition, source_url, sha256) "
                + "values (?, ?, (select pk_id from sunnah_collection where name = ?), ?, ?, ?, ?, ?, ?)", id, b.code(),
                b.collection(), title, author, content.get("authorDied").asInt(), content.get("edition").asString(), source,
                b.sha256());
        List<Object[]> rows = new ArrayList<>();
        for (JsonNode p : content.get("passages")) {
            rows.add(new Object[] {id, p.get("position").asInt(), p.get("number").isNull() ? null : p.get("number").asInt(),
                p.get("volume").asInt(), p.get("page").asInt(), p.get("text").asString()});
        }
        write("insert into hadith_commentary_passage (commentary_id, position, number_in_book, volume, page, text) "
                + "values (?, ?, ?, ?, ?, ?)", rows);
        jdbc.update("insert into content_source (code, name, resource_path, sha256, licence, source_url, obtained_on) "
                + "values (?, ?, ?, ?, ?, ?, ?)", b.code(), title + " — " + author, b.file(), b.sha256(), LICENCE, source,
                Date.valueOf(LocalDate.parse(content.get("obtainedOn").asString())));
    }

    /**
     * Joins the passages to the hadiths that are there, in place of the earlier links.
     *
     * @param b       the commentary
     * @param content its file, verified
     * @param hadiths book, number and occurrence → row
     */
    private void join(CommentaryFile b, JsonNode content, Map<String, Integer> hadiths) {
        Map<Integer, Integer> passages = new HashMap<>();
        jdbc.query("select p.position, p.pk_id from hadith_commentary_passage p join hadith_commentary c "
                + "on c.pk_id = p.commentary_id where c.code = ?", rs -> {
                    passages.put(rs.getInt(1), rs.getInt(2));
                }, b.code());
        jdbc.update("delete from hadith_commentary_link where passage_id in (select p.pk_id from hadith_commentary_passage p "
                + "join hadith_commentary c on c.pk_id = p.commentary_id where c.code = ?)", b.code());
        List<Object[]> rows = new ArrayList<>();
        for (JsonNode p : content.get("passages")) {
            for (JsonNode h : p.get("hadiths")) {
                Integer hadith = hadiths.get(key(h.get("book").asString(), h.get("number").asString(), h.get("occurrence").asInt()));
                if (hadith != null) {
                    rows.add(new Object[] {passages.get(p.get("position").asInt()), hadith});
                }
            }
        }
        write("insert into hadith_commentary_link (passage_id, hadith_id) values (?, ?)", rows);
    }

    /**
     * Writes many rows, some hundreds together.
     *
     * @param sql  the statement
     * @param rows its values
     */
    private void write(String sql, List<Object[]> rows) {
        for (int i = 0; i < rows.size(); i += BATCH) {
            jdbc.batchUpdate(sql, rows.subList(i, Math.min(rows.size(), i + BATCH)));
        }
    }

    /**
     * What names a hadith in its collection.
     *
     * @param book       its book's number
     * @param number     its number
     * @param occurrence which of those with this number in the book
     * @return the key
     */
    private static String key(String book, String number, int occurrence) {
        return book + "|" + number + "|" + occurrence;
    }
}
