package db.migration;

import db.migration.support.Catalogue;
import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The reciter catalogue (F3, F4, F11): riwayat, reciters, recitations, the surahs each holds, the audio sources in
 * order and the ayah timings — from mp3quran.net and EveryAyah, as chosen with the author ({@value #SELECTION}).
 *
 * <p>A <b>repeatable</b> migration (the author's decision of 2026-12-01): Flyway runs it after the versioned ones, and
 * again whenever a catalogue file changes ({@link Catalogue#checksum(int)}). Adding, changing or removing a reciter is a
 * change to the reviewed files, never a new migration. Each run:
 * <ol>
 *   <li>reads every file and verifies it against {@link Catalogue#MANIFEST};</li>
 *   <li>checks every row against the sources, as the first import did: the reciter and the moshaf exist, the riwayah
 *       and the style are the source's, every surah's audio file answered {@code 200} with audio on the check day, the
 *       EveryAyah folder exists with its bitrate; every timing file is checked against the Tanzil ayah count — a
 *       failing surah only if listed with its reason in {@value #EXCLUSIONS}, and a listed surah that passes stops the
 *       run;</li>
 *   <li>only then writes the <b>difference</b> with the database: rows added, changed or removed; what did not change
 *       is not touched. The ids are the files' own and never change — visitors keep a recitation's id in their
 *       settings.</li>
 * </ol>
 * Timings are kept for Hafs recitations only: another riwayah counts the ayahs differently.
 */
public class R__01_Reciters extends BaseJavaMigration {

    /** mp3quran's reciters in Arabic. */
    static final String RECITERS_AR = "content/mp3quran/reciters-ar.json";

    /** mp3quran's reciters in English. */
    static final String RECITERS_EN = "content/mp3quran/reciters-en.json";

    /** mp3quran's riwayat in Arabic. */
    static final String RIWAYAT_AR = "content/mp3quran/riwayat-ar.json";

    /** mp3quran's riwayat in English. */
    static final String RIWAYAT_EN = "content/mp3quran/riwayat-en.json";

    /** The recitations mp3quran has timings for. */
    static final String TIMING_READS = "content/mp3quran/ayat-timing-reads.json";

    /** The SHA-256 of every timing file, {@code <read>/<surah>.json}. */
    static final String TIMINGS_MANIFEST = "content/mp3quran/timings/SHA256SUMS";

    /** EveryAyah's own list of its folders. */
    static final String EVERYAYAH = "content/everyayah/recitations.js";

    /** Our selection: every recitation, in the order shown. */
    static final String SELECTION = "content/reviewed/recitations.csv";

    /** The surahs whose mp3quran timings fail the checks, each with its reason. */
    static final String EXCLUSIONS = "content/reviewed/timing-exclusions.csv";

    /** Every audio file requested once ({@code HEAD}). */
    static final String AUDIO_CHECK = "content/reviewed/audio-check.csv";

    /** Raised when this code changes what it writes, so that Flyway runs it again. */
    private static final int CODE_VERSION = 1;

    /** mp3quran's id of Hafs an Asim — the riwayah of the shipped Tanzil text. */
    static final int HAFS = 1;

    /** «by the riwayah of», written before the riwayah in a few of mp3quran's labels. */
    static final String RIWAYAH_PREFIX = "برواية ";

    /** A riwayah named as a reading with both its narrators: «قراءة qari بروايتي rawi». */
    private static final Pattern READING = Pattern.compile("^قراءة (.+) بروايتي (.+)$");

    /** The number of surahs. */
    private static final int SURAHS = 114;

    /** Rows per database round trip. */
    private static final int BATCH = 1000;

    /** Reads the JSON files. */
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** The catalogue's files, read once per run. */
    private Catalogue catalogue;

    /** Created by Flyway. */
    public R__01_Reciters() {
        // the catalogue is read when Flyway asks for the checksum or runs the migration
    }

    /**
     * The checksum of the catalogue files: a change runs this migration again.
     *
     * @return the checksum
     */
    @Override
    public Integer getChecksum() {
        return catalogue().checksum(CODE_VERSION);
    }

    /**
     * Verifies, checks and writes the difference.
     *
     * @param context Flyway's context, giving the connection of this migration's transaction
     * @throws Exception if a file is changed or a check fails — nothing is written
     */
    @Override
    public void migrate(Context context) throws Exception {
        Catalogue files = catalogue();
        JsonNode recitersAr = JSON.readTree(files.read(RECITERS_AR));
        JsonNode recitersEn = JSON.readTree(files.read(RECITERS_EN));
        Map<Integer, JsonNode> riwayahAr = ContentFiles.byId(JSON.readTree(files.read(RIWAYAT_AR)).get("riwayat"));
        Map<Integer, JsonNode> riwayahEn = ContentFiles.byId(JSON.readTree(files.read(RIWAYAT_EN)).get("riwayat"));
        Set<Integer> timed = new HashSet<>();
        for (JsonNode r : JSON.readTree(files.read(TIMING_READS))) {
            timed.add(r.get("id").asInt());
        }
        Map<String, JsonNode> folders = new HashMap<>();
        for (Map.Entry<String, JsonNode> e : JSON.readTree(files.read(EVERYAYAH)).properties()) {
            if (e.getValue().has("subfolder")) {
                folders.put(e.getValue().get("subfolder").asString(), e.getValue());
            }
        }
        Map<String, String> manifest = ContentFiles.manifest(files.text(TIMINGS_MANIFEST));
        Map<String, Boolean> audio = audioCheck(files.text(AUDIO_CHECK));
        Set<String> exclusions = new HashSet<>();
        for (String[] row : ContentFiles.csv(files.text(EXCLUSIONS), 3)) {
            ContentFiles.check(!row[2].isBlank(), "an exclusion without its reason");
            exclusions.add(row[0] + "|" + row[1]);
        }
        Map<Integer, JsonNode> reciterAr = ContentFiles.byId(recitersAr.get("reciters"));
        Map<Integer, JsonNode> reciterEn = ContentFiles.byId(recitersEn.get("reciters"));

        Connection connection = context.getConnection();
        int[] ayahCounts = ayahCounts(connection);
        Map<Integer, Reciter> reciters = new LinkedHashMap<>();
        Map<Integer, Integer> reciterOfMp3quran = new HashMap<>();
        List<Recitation> recitations = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        Set<Integer> riwayat = new TreeSet<>();
        for (String[] row : ContentFiles.csv(files.text(SELECTION), 11)) {
            int id = Integer.parseInt(row[0]);
            int reciterId = Integer.parseInt(row[1]);
            int mp3quranId = Integer.parseInt(row[2]);
            ContentFiles.check(id > 0 && ids.add(id), "one row per recitation id (" + row[0] + ")");
            ContentFiles.check(reciterAr.containsKey(mp3quranId) && reciterEn.containsKey(mp3quranId),
                    "mp3quran reciter " + mp3quranId);
            Integer known = reciterOfMp3quran.putIfAbsent(mp3quranId, reciterId);
            ContentFiles.check(known == null || known == reciterId, "one reciter id per mp3quran reciter (" + mp3quranId
                    + ")");
            Reciter existing = reciters.get(reciterId);
            ContentFiles.check(existing == null || existing.mp3quranId == mp3quranId, "one mp3quran reciter per reciter id ("
                    + reciterId + ")");
            reciters.putIfAbsent(reciterId, new Reciter(reciterId, mp3quranId,
                    reciterAr.get(mp3quranId).get("name").asString().strip(),
                    reciterEn.get(mp3quranId).get("name").asString().strip().replaceAll("\\s+", " ")));
            Recitation r = row[3].equals("MP3QURAN")
                    ? fromMp3quran(row, reciterAr.get(mp3quranId), reciterEn.get(mp3quranId), riwayahAr, audio, timed)
                    : fromEveryAyah(row, folders, audio);
            r.reciterId = reciterId;
            for (String folder : ContentFiles.split(row[9])) {
                r.sources.add(everyAyahSource(folder, folders, audio));
            }
            riwayat.add(r.riwayahId);
            recitations.add(r);
        }
        readTimings(files, recitations, manifest, exclusions, ayahCounts);

        writeRiwayat(connection, riwayat, riwayahAr, riwayahEn);
        Set<Integer> recitationIds = new HashSet<>();
        for (Recitation r : recitations) {
            recitationIds.add(r.id);
        }
        removeRecitations(connection, recitationIds);
        removeReciters(connection, reciters.keySet());
        writeReciters(connection, reciters.values());
        writeRecitations(connection, recitations);
        files.recordSources(connection, "RECITERS");
    }

    /**
     * The catalogue's files, read once.
     *
     * @return the catalogue
     */
    private Catalogue catalogue() {
        if (catalogue == null) {
            try {
                catalogue = new Catalogue();
            } catch (IOException e) {
                throw new IllegalStateException("The catalogue manifest cannot be read", e);
            }
        }
        return catalogue;
    }

    /**
     * A recitation of the selection that is an mp3quran moshaf.
     *
     * @param row       the selection row
     * @param reciterAr the reciter in mp3quran's Arabic catalogue
     * @param reciterEn the reciter in mp3quran's English catalogue
     * @param riwayat   mp3quran's riwayat in Arabic, by id
     * @param audio     the audio check
     * @param timed     the moshafs mp3quran has timings for
     * @return the recitation, checked
     */
    static Recitation fromMp3quran(String[] row, JsonNode reciterAr, JsonNode reciterEn, Map<Integer, JsonNode> riwayat,
                                   Map<String, Boolean> audio, Set<Integer> timed) {
        int moshafId = Integer.parseInt(row[4]);
        JsonNode ar = moshaf(reciterAr, moshafId);
        JsonNode en = moshaf(reciterEn, moshafId);
        Recitation r = new Recitation();
        r.id = Integer.parseInt(row[0]);
        r.provider = "MP3QURAN";
        r.moshafId = moshafId;
        r.nameAr = ar.get("name").asString();
        r.nameEn = en.get("name").asString();
        r.riwayahId = ar.get("rewaya_id").asInt();
        ContentFiles.check(r.riwayahId == Integer.parseInt(row[5]), "the riwayah of moshaf " + moshafId);
        String label = labelAfterRiwayah(r.nameAr, riwayat.get(r.riwayahId).get("name").asString());
        ContentFiles.check(label != null, "moshaf " + moshafId + " is named after its riwayah");
        r.style = styleOf(label);
        ContentFiles.check(r.style.equals(row[6]), "the style of moshaf " + moshafId + " is «" + r.style + "»");
        for (String s : ar.get("surah_list").asString().split(",")) {
            int surah = Integer.parseInt(s);
            ContentFiles.check(Boolean.TRUE.equals(audio.get("MP3QURAN|" + moshafId + "|" + surah + "|0")),
                    "the audio file of surah " + surah + " of moshaf " + moshafId);
            r.surahs.add(surah);
        }
        ContentFiles.check(r.surahs.size() == ar.get("surah_total").asInt(), "the surah count of moshaf " + moshafId);
        r.sources.add(new Source("SURAH_FILE", "MP3QURAN", ar.get("server").asString() + "{surah}.mp3", null));
        r.timed = r.riwayahId == HAFS && timed.contains(moshafId);
        return r;
    }

    /**
     * A recitation of the selection that is one or more EveryAyah folders of the same recording.
     *
     * @param row     the selection row
     * @param folders EveryAyah's folders
     * @param audio   the audio check
     * @return the recitation, checked
     */
    static Recitation fromEveryAyah(String[] row, Map<String, JsonNode> folders, Map<String, Boolean> audio) {
        ContentFiles.check(row[3].equals("EVERYAYAH"), "a provider MP3QURAN or EVERYAYAH (row " + row[0] + ")");
        ContentFiles.check(!row[7].isBlank() && !row[8].isBlank(), "the label of EveryAyah row " + row[0]);
        ContentFiles.check(row[9].isBlank(), "an EveryAyah recitation has no fallback of its own (row " + row[0] + ")");
        Recitation r = new Recitation();
        r.id = Integer.parseInt(row[0]);
        r.provider = "EVERYAYAH";
        r.nameAr = row[7];
        r.nameEn = row[8];
        r.riwayahId = Integer.parseInt(row[5]);
        ContentFiles.check(r.riwayahId == HAFS, "EveryAyah's folders without a riwayah in their name are Hafs (row "
                + row[0] + ")");
        r.style = row[6];
        for (String folder : ContentFiles.split(row[4])) {
            r.sources.add(everyAyahSource(folder, folders, audio));
        }
        ContentFiles.check(!r.sources.isEmpty(), "the folders of EveryAyah row " + row[0]);
        for (int s = 1; s <= SURAHS; s++) {
            r.surahs.add(s);
        }
        return r;
    }

    /**
     * An EveryAyah folder as an audio source, after checking that it exists with its bitrate and that the first and
     * the last ayah of every surah answered with audio.
     *
     * @param folder  the folder's name
     * @param folders EveryAyah's folders
     * @param audio   the audio check
     * @return the source
     */
    static Source everyAyahSource(String folder, Map<String, JsonNode> folders, Map<String, Boolean> audio) {
        JsonNode f = folders.get(folder);
        ContentFiles.check(f != null, "EveryAyah folder " + folder + " in its own list");
        String bitrate = f.get("bitrate").asString().toLowerCase(Locale.ROOT);
        ContentFiles.check(bitrate.matches("\\d+kbps"), "the bitrate of " + folder);
        int checked = 0;
        for (Map.Entry<String, Boolean> e : audio.entrySet()) {
            if (e.getKey().startsWith("EVERYAYAH|" + folder + "|")) {
                ContentFiles.check(e.getValue(), "EveryAyah file " + e.getKey());
                checked++;
            }
        }
        ContentFiles.check(checked >= SURAHS, "the first and last ayah of every surah of " + folder + " were checked");
        return new Source("AYAH_FILE", "EVERYAYAH", "https://everyayah.com/data/" + folder + "/{surah}{ayah}.mp3",
                Integer.parseInt(bitrate.replace("kbps", "")));
    }

    /**
     * The part of a moshaf's label after the name of its riwayah — mp3quran names every moshaf «riwayah - …». A few
     * labels write it a little differently (seen 2026-12-07 on Saber Abdel Hakam's moshafs): «برواية» before the
     * riwayah, two spaces inside its name, or the way (طريق) written «-التوسط-» right after it. These are read as the
     * same riwayah; any other label is refused.
     *
     * @param moshafName  mp3quran's label of the moshaf
     * @param riwayahName mp3quran's name of the moshaf's riwayah
     * @return the rest of the label, or {@code null} when the label does not begin with the riwayah
     */
    static String labelAfterRiwayah(String moshafName, String riwayahName) {
        String label = moshafName.strip().replaceAll("\\s+", " ");
        if (label.startsWith(RIWAYAH_PREFIX)) {
            label = label.substring(RIWAYAH_PREFIX.length());
        }
        String riwayah = riwayahName.strip().replaceAll("\\s+", " ") + " -";
        return label.startsWith(riwayah) ? label.substring(riwayah.length()).strip() : null;
    }

    /**
     * The style a moshaf's label names after its riwayah: its last part, after any way (طريق) or note before it — e.g.
     * «بالتوسط - المصحف المجود».
     *
     * @param label the part of mp3quran's label after «riwayah - »
     * @return {@code MURATTAL}, {@code MUJAWWAD}, {@code MUALLIM}, or empty when the label names no style
     */
    static String styleOf(String label) {
        String[] parts = label.split(" - ");
        return switch (parts[parts.length - 1].strip()) {
            case "مرتل" -> "MURATTAL";
            case "المصحف المجود" -> "MUJAWWAD";
            case "المصحف المعلم" -> "MUALLIM";
            default -> "";
        };
    }

    /**
     * Reads and checks the timings of every timed recitation, from one zip per moshaf, each file verified against the
     * manifest.
     *
     * @param files       the catalogue
     * @param recitations the recitations
     * @param manifest    the SHA-256 of every timing file
     * @param exclusions  the reviewed failing surahs, as {@code "read|surah"} or {@code "read|*"}
     * @param ayahCounts  the Tanzil ayah count of every surah (index = surah)
     * @throws IOException if a file cannot be read
     */
    private static void readTimings(Catalogue files, List<Recitation> recitations, Map<String, String> manifest,
                                    Set<String> exclusions, int[] ayahCounts) throws IOException {
        Set<String> excludedSeen = new HashSet<>();
        for (Recitation r : recitations) {
            if (!r.timed) {
                continue;
            }
            Map<String, byte[]> zip = ContentFiles.unzip(ContentFiles.readUnverified(
                    "content/mp3quran/timings/" + r.moshafId + ".zip"));
            String whole = r.moshafId + "|*";
            int failing = 0;
            for (int surah : r.surahs) {
                String name = String.format("%03d.json", surah);
                String key = r.moshafId + "/" + name;
                byte[] bytes = zip.get(name);
                ContentFiles.check(bytes != null && manifest.containsKey(key), "timing file " + key);
                ContentFiles.check(ContentFiles.sha256(bytes).equals(manifest.get(key)), "checksum of timing file " + key);
                List<int[]> rows = timingRows(JSON.readTree(bytes));
                String problem = timingProblem(rows, ayahCounts[surah]);
                if (exclusions.contains(whole)) {
                    failing += problem == null ? 0 : 1;
                    continue;
                }
                String one = r.moshafId + "|" + surah;
                if (exclusions.contains(one)) {
                    ContentFiles.check(problem != null, "excluded timings " + one + " pass the checks — remove the exclusion");
                    excludedSeen.add(one);
                    continue;
                }
                ContentFiles.check(problem == null, "the timings of moshaf " + r.moshafId + ", surah " + surah + ": " + problem);
                for (int[] row : rows) {
                    r.timings.add(new int[] {surah, row[0], row[1], row[2]});
                }
            }
            if (exclusions.contains(whole)) {
                ContentFiles.check(failing * 2 > r.surahs.size(), "a recitation excluded whole (" + whole
                        + ") fails in most of its surahs — " + failing + " of " + r.surahs.size());
                excludedSeen.add(whole);
            }
        }
        ContentFiles.check(excludedSeen.equals(exclusions), "every exclusion names a timed surah of the selection");
    }

    /**
     * Checks one surah's timing file: ayahs 1 to the last of the Tanzil count, ayah 0 allowed before them, every ayah
     * with an end after its start, every start at or after the one before.
     *
     * @param rows  the file's rows: {ayah, start, end}
     * @param ayahs the surah's number of ayahs
     * @return {@code null} when it passes, otherwise what is wrong
     */
    static String timingProblem(List<int[]> rows, int ayahs) {
        int first = rows.isEmpty() ? -1 : rows.getFirst()[0];
        int expected = first == 0 ? 0 : 1;
        if (rows.size() != ayahs + 1 - expected) {
            return rows.size() + " rows for " + ayahs + " ayahs";
        }
        int previousStart = -1;
        for (int[] row : rows) {
            if (row[0] != expected++) {
                return "ayah " + row[0] + " out of order";
            }
            if (row[1] < 0 || row[2] <= row[1] || row[1] < previousStart) {
                return "the times of ayah " + row[0];
            }
            previousStart = row[1];
        }
        return null;
    }

    /**
     * The rows of one timing file: only the ayah number and its times are taken.
     *
     * @param json the file
     * @return {ayah, start ms, end ms}, in the file's order
     */
    static List<int[]> timingRows(JsonNode json) {
        List<int[]> rows = new ArrayList<>();
        for (JsonNode r : json) {
            rows.add(new int[] {r.get("ayah").asInt(), r.get("start_time").asInt(), r.get("end_time").asInt()});
        }
        return rows;
    }

    /**
     * The rawi and the qari named by mp3quran's name of a riwayah: «rawi عن qari» («ورش عن نافع»), with a way (طريق)
     * after the qari left out («قالون عن نافع من طريق أبي نشيط» → قالون, نافع), or «قراءة qari بروايتي rawi» for a
     * reading given with both its narrators («قراءة يعقوب الحضرمي بروايتي رويس وروح» → رويس وروح, يعقوب الحضرمي).
     *
     * @param nameAr mp3quran's Arabic name of the riwayah
     * @return {rawi, qari}, or {@code null} when the name has neither form
     */
    static String[] rawiAndQari(String nameAr) {
        String name = nameAr.strip().replaceAll("\\s+", " ");
        Matcher reading = READING.matcher(name);
        if (reading.matches()) {
            return new String[] {reading.group(2).strip(), reading.group(1).strip()};
        }
        String[] parts = name.split(" عن ", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            return null;
        }
        return new String[] {parts[0].strip(), parts[1].split(" من طريق ", 2)[0].strip()};
    }

    /**
     * Inserts or updates the riwayat the selection uses (a riwayah is never removed: a radio may name it).
     *
     * @param connection the migration's connection
     * @param ids        the riwayat used
     * @param ar         mp3quran's riwayat in Arabic
     * @param en         mp3quran's riwayat in English
     * @throws SQLException if a row is refused
     */
    static void writeRiwayat(Connection connection, Set<Integer> ids, Map<Integer, JsonNode> ar,
                             Map<Integer, JsonNode> en) throws SQLException {
        String sql = "insert into riwayah (pk_id, name_ar, name_en, rawi_ar, qari_ar, matches_displayed_text) "
                + "values (?, ?, ?, ?, ?, ?) on conflict (pk_id) do update set name_ar = excluded.name_ar, "
                + "name_en = excluded.name_en, rawi_ar = excluded.rawi_ar, qari_ar = excluded.qari_ar, "
                + "matches_displayed_text = excluded.matches_displayed_text, updated_at = now() "
                + "where (riwayah.name_ar, riwayah.name_en, riwayah.rawi_ar, riwayah.qari_ar, riwayah.matches_displayed_text) "
                + "is distinct from (excluded.name_ar, excluded.name_en, excluded.rawi_ar, excluded.qari_ar, "
                + "excluded.matches_displayed_text)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int id : ids) {
                ContentFiles.check(ar.containsKey(id) && en.containsKey(id), "mp3quran riwayah " + id);
                String nameAr = ar.get(id).get("name").asString();
                String[] parts = rawiAndQari(nameAr);
                ContentFiles.check(parts != null, "riwayah «" + nameAr + "» is named «rawi عن qari» or «قراءة qari بروايتي rawi»");
                ContentFiles.check(id != HAFS || nameAr.equals("حفص عن عاصم"), "mp3quran's riwayah 1 is Hafs an Asim");
                ps.setShort(1, (short) id);
                ps.setString(2, nameAr);
                ps.setString(3, en.get(id).get("name").asString().strip());
                ps.setString(4, parts[0].strip());
                ps.setString(5, parts[1].strip());
                ps.setBoolean(6, id == HAFS);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Removes the recitations no longer in the selection, with their surahs, sources, source checks and timings.
     *
     * @param connection the migration's connection
     * @param keep       the recitations of the selection
     * @throws SQLException if a row cannot be removed
     */
    private static void removeRecitations(Connection connection, Set<Integer> keep) throws SQLException {
        Set<Integer> gone = new TreeSet<>(ids(connection, "select pk_id from recitation"));
        gone.removeAll(keep);
        if (gone.isEmpty()) {
            return;
        }
        Object[] array = gone.toArray();
        for (String sql : List.of(
                "delete from audio_source_check where audio_source_id in "
                        + "(select pk_id from audio_source where recitation_id = any (?))",
                "delete from ayah_timing where recitation_id = any (?)",
                "delete from recitation_surah where recitation_id = any (?)",
                "delete from audio_source where recitation_id = any (?)",
                "delete from recitation where pk_id = any (?)")) {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setArray(1, connection.createArrayOf("smallint", array));
                ps.executeUpdate();
            }
        }
    }

    /**
     * Removes the reciters no longer in the selection; a radio station linked to one keeps its channel, unlinked.
     *
     * @param connection the migration's connection
     * @param keep       the reciters of the selection
     * @throws SQLException if a row cannot be removed
     */
    private static void removeReciters(Connection connection, Set<Integer> keep) throws SQLException {
        Set<Integer> gone = new TreeSet<>(ids(connection, "select pk_id from reciter"));
        gone.removeAll(keep);
        if (gone.isEmpty()) {
            return;
        }
        Object[] array = gone.toArray();
        for (String sql : List.of("update radio_station set reciter_id = null, updated_at = now() where reciter_id = any (?)",
                "delete from reciter where pk_id = any (?)")) {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setArray(1, connection.createArrayOf("smallint", array));
                ps.executeUpdate();
            }
        }
    }

    /**
     * Inserts or updates the reciters, with mp3quran's names.
     *
     * @param connection the migration's connection
     * @param reciters   the reciters of the selection
     * @throws SQLException if a row is refused
     */
    private static void writeReciters(Connection connection, Iterable<Reciter> reciters) throws SQLException {
        String sql = "insert into reciter (pk_id, name_ar, name_en, mp3quran_id) values (?, ?, ?, ?) "
                + "on conflict (pk_id) do update set name_ar = excluded.name_ar, name_en = excluded.name_en, "
                + "mp3quran_id = excluded.mp3quran_id, updated_at = now() "
                + "where (reciter.name_ar, reciter.name_en, reciter.mp3quran_id) "
                + "is distinct from (excluded.name_ar, excluded.name_en, excluded.mp3quran_id)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (Reciter r : reciters) {
                ps.setShort(1, (short) r.id);
                ps.setString(2, r.nameAr);
                ps.setString(3, r.nameEn);
                ps.setInt(4, r.mp3quranId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Inserts or updates the recitations, then their surahs, sources and timings — each only where it differs.
     *
     * @param connection  the migration's connection
     * @param recitations the recitations of the selection
     * @throws SQLException if a row is refused
     */
    private static void writeRecitations(Connection connection, List<Recitation> recitations) throws SQLException {
        String rec = "insert into recitation (pk_id, reciter_id, riwayah_id, style, name_ar, name_en, provider, "
                + "mp3quran_moshaf_id, surah_count, has_timings) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                + "on conflict (pk_id) do update set reciter_id = excluded.reciter_id, riwayah_id = excluded.riwayah_id, "
                + "style = excluded.style, name_ar = excluded.name_ar, name_en = excluded.name_en, "
                + "provider = excluded.provider, mp3quran_moshaf_id = excluded.mp3quran_moshaf_id, "
                + "surah_count = excluded.surah_count, has_timings = excluded.has_timings, updated_at = now() "
                + "where (recitation.reciter_id, recitation.riwayah_id, recitation.style, recitation.name_ar, "
                + "recitation.name_en, recitation.provider, recitation.mp3quran_moshaf_id, recitation.surah_count, "
                + "recitation.has_timings) is distinct from (excluded.reciter_id, excluded.riwayah_id, excluded.style, "
                + "excluded.name_ar, excluded.name_en, excluded.provider, excluded.mp3quran_moshaf_id, "
                + "excluded.surah_count, excluded.has_timings)";
        try (PreparedStatement pr = connection.prepareStatement(rec)) {
            for (Recitation r : recitations) {
                pr.setShort(1, (short) r.id);
                pr.setShort(2, (short) r.reciterId);
                pr.setShort(3, (short) r.riwayahId);
                if (r.style.isEmpty()) {
                    pr.setNull(4, Types.VARCHAR);
                } else {
                    pr.setString(4, r.style);
                }
                pr.setString(5, r.nameAr);
                pr.setString(6, r.nameEn);
                pr.setString(7, r.provider);
                if (r.moshafId == 0) {
                    pr.setNull(8, Types.INTEGER);
                } else {
                    pr.setInt(8, r.moshafId);
                }
                pr.setShort(9, (short) r.surahs.size());
                pr.setBoolean(10, !r.timings.isEmpty());
                pr.addBatch();
            }
            pr.executeBatch();
        }
        writeSurahs(connection, recitations);
        writeSources(connection, recitations);
        writeTimings(connection, recitations);
    }

    /**
     * Adds and removes the surahs each recitation holds.
     *
     * @param connection  the migration's connection
     * @param recitations the recitations of the selection
     * @throws SQLException if a row is refused
     */
    private static void writeSurahs(Connection connection, List<Recitation> recitations) throws SQLException {
        Map<Integer, Set<Integer>> existing = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select recitation_id, surah_id from recitation_surah")) {
            while (rs.next()) {
                existing.computeIfAbsent(rs.getInt(1), k -> new HashSet<>()).add(rs.getInt(2));
            }
        }
        try (PreparedStatement add = connection.prepareStatement(
                "insert into recitation_surah (recitation_id, surah_id) values (?, ?)");
             PreparedStatement remove = connection.prepareStatement(
                     "delete from recitation_surah where recitation_id = ? and surah_id = ?")) {
            for (Recitation r : recitations) {
                Set<Integer> have = existing.getOrDefault(r.id, Set.of());
                Set<Integer> want = new HashSet<>(r.surahs);
                for (int s : want) {
                    if (!have.contains(s)) {
                        add.setShort(1, (short) r.id);
                        add.setShort(2, (short) s);
                        add.addBatch();
                    }
                }
                for (int s : have) {
                    if (!want.contains(s)) {
                        remove.setShort(1, (short) r.id);
                        remove.setShort(2, (short) s);
                        remove.addBatch();
                    }
                }
            }
            remove.executeBatch();
            add.executeBatch();
        }
    }

    /**
     * Inserts, updates and removes the audio sources of each recitation, by their order; a source's health checks go
     * with it when it is removed.
     *
     * @param connection  the migration's connection
     * @param recitations the recitations of the selection
     * @throws SQLException if a row is refused
     */
    private static void writeSources(Connection connection, List<Recitation> recitations) throws SQLException {
        Map<String, Source> existing = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select recitation_id, priority, kind, provider, url_template, bitrate_kbps "
                     + "from audio_source")) {
            while (rs.next()) {
                int bitrate = rs.getInt(6);
                existing.put(rs.getInt(1) + "|" + rs.getInt(2), new Source(rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.wasNull() ? null : bitrate));
            }
        }
        String upsert = "insert into audio_source (recitation_id, priority, kind, provider, url_template, bitrate_kbps, "
                + "download_allowed) values (?, ?, ?, ?, ?, ?, false) on conflict (recitation_id, priority) do update "
                + "set kind = excluded.kind, provider = excluded.provider, url_template = excluded.url_template, "
                + "bitrate_kbps = excluded.bitrate_kbps, updated_at = now()";
        try (PreparedStatement ps = connection.prepareStatement(upsert);
             PreparedStatement checks = connection.prepareStatement("delete from audio_source_check where "
                     + "audio_source_id in (select pk_id from audio_source where recitation_id = ? and priority > ?)");
             PreparedStatement extra = connection.prepareStatement(
                     "delete from audio_source where recitation_id = ? and priority > ?")) {
            for (Recitation r : recitations) {
                int priority = 1;
                for (Source s : r.sources) {
                    if (!s.equals(existing.get(r.id + "|" + priority))) {
                        ps.setShort(1, (short) r.id);
                        ps.setShort(2, (short) priority);
                        ps.setString(3, s.kind());
                        ps.setString(4, s.provider());
                        ps.setString(5, s.urlTemplate());
                        if (s.bitrate() == null) {
                            ps.setNull(6, Types.SMALLINT);
                        } else {
                            ps.setShort(6, s.bitrate().shortValue());
                        }
                        ps.addBatch();
                    }
                    priority++;
                }
                checks.setShort(1, (short) r.id);
                checks.setShort(2, (short) r.sources.size());
                checks.addBatch();
                extra.setShort(1, (short) r.id);
                extra.setShort(2, (short) r.sources.size());
                extra.addBatch();
            }
            checks.executeBatch();
            extra.executeBatch();
            ps.executeBatch();
        }
    }

    /**
     * Rewrites the timings of each recitation whose timings differ from the files; the others are not touched.
     *
     * @param connection  the migration's connection
     * @param recitations the recitations of the selection
     * @throws SQLException if a row is refused
     */
    private static void writeTimings(Connection connection, List<Recitation> recitations) throws SQLException {
        Map<Integer, List<int[]>> existing = new TreeMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select recitation_id, surah_id, ayah_number, start_ms, end_ms "
                     + "from ayah_timing order by recitation_id, surah_id, ayah_number")) {
            while (rs.next()) {
                existing.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                        .add(new int[] {rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5)});
            }
        }
        try (PreparedStatement clear = connection.prepareStatement("delete from ayah_timing where recitation_id = ?");
             PreparedStatement add = connection.prepareStatement("insert into ayah_timing (recitation_id, surah_id, "
                     + "ayah_number, start_ms, end_ms) values (?, ?, ?, ?, ?)")) {
            int rows = 0;
            for (Recitation r : recitations) {
                List<int[]> want = new ArrayList<>(r.timings);
                want.sort((a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
                if (same(existing.getOrDefault(r.id, List.of()), want)) {
                    continue;
                }
                clear.setShort(1, (short) r.id);
                clear.executeUpdate();
                for (int[] t : want) {
                    add.setShort(1, (short) r.id);
                    add.setShort(2, (short) t[0]);
                    add.setShort(3, (short) t[1]);
                    add.setInt(4, t[2]);
                    add.setInt(5, t[3]);
                    add.addBatch();
                    if (++rows % BATCH == 0) {
                        add.executeBatch();
                    }
                }
            }
            add.executeBatch();
        }
    }

    /**
     * Whether two lists of timing rows hold the same rows in the same order.
     *
     * @param a one list
     * @param b the other
     * @return {@code true} when equal
     */
    private static boolean same(List<int[]> a, List<int[]> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!Arrays.equals(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * The ids a query returns.
     *
     * @param connection the migration's connection
     * @param sql        a query of one integer column
     * @return the ids
     * @throws SQLException if it fails
     */
    private static Set<Integer> ids(Connection connection, String sql) throws SQLException {
        Set<Integer> ids = new HashSet<>();
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                ids.add(rs.getInt(1));
            }
        }
        return ids;
    }

    /**
     * A moshaf of a reciter.
     *
     * @param reciter the reciter's entry
     * @param id      the moshaf id
     * @return the moshaf's entry
     */
    private static JsonNode moshaf(JsonNode reciter, int id) {
        for (JsonNode m : reciter.get("moshaf")) {
            if (m.get("id").asInt() == id) {
                return m;
            }
        }
        throw new IllegalStateException("Content import stopped — check failed: moshaf " + id + " of reciter "
                + reciter.get("id").asInt());
    }

    /**
     * The Tanzil ayah count of every surah, from the imported {@code surah} table.
     *
     * @param connection the migration's connection
     * @return index = surah number
     * @throws SQLException if it cannot be read
     */
    static int[] ayahCounts(Connection connection) throws SQLException {
        int[] counts = new int[SURAHS + 1];
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select pk_id, ayah_count from surah")) {
            while (rs.next()) {
                counts[rs.getInt(1)] = rs.getInt(2);
            }
        }
        return counts;
    }

    /**
     * The audio check: {@code provider,key,surah,ayah,status,bytes,content_type} per file.
     *
     * @param csv the file's content
     * @return {@code "provider|key|surah|ayah"} → whether it answered {@code 200} with audio
     */
    static Map<String, Boolean> audioCheck(String csv) {
        Map<String, Boolean> map = new HashMap<>();
        for (String[] r : ContentFiles.csv(csv, 7)) {
            map.put(r[0] + "|" + r[1] + "|" + r[2] + "|" + r[3], r[4].equals("200") && r[6].startsWith("audio/"));
        }
        return map;
    }

    /**
     * A reciter of the selection.
     *
     * @param id         our id
     * @param mp3quranId mp3quran's id
     * @param nameAr     mp3quran's Arabic name
     * @param nameEn     mp3quran's English name
     */
    record Reciter(int id, int mp3quranId, String nameAr, String nameEn) {
    }

    /** A recitation of the selection. */
    static final class Recitation {

        /** Our id. */
        int id;

        /** Our reciter id. */
        int reciterId;

        /** mp3quran's riwayah id. */
        int riwayahId;

        /** The style's name, or empty. */
        String style;

        /** The source's label in Arabic. */
        String nameAr;

        /** The source's label in English. */
        String nameEn;

        /** {@code MP3QURAN} or {@code EVERYAYAH}. */
        String provider;

        /** mp3quran's moshaf id, or 0. */
        int moshafId;

        /** Whether mp3quran's timings are kept for it. */
        boolean timed;

        /** The surahs it holds, in order. */
        final List<Integer> surahs = new ArrayList<>();

        /** Its sources, in order. */
        final List<Source> sources = new ArrayList<>();

        /** Its checked timings: {surah, ayah, start ms, end ms}. */
        final List<int[]> timings = new ArrayList<>();

        /**
         * For messages.
         *
         * @return the id
         */
        @Override
        public String toString() {
            return "recitation " + id;
        }
    }

    /**
     * An audio source.
     *
     * @param kind        {@code SURAH_FILE} or {@code AYAH_FILE}
     * @param provider    {@code MP3QURAN} or {@code EVERYAYAH}
     * @param urlTemplate the address template
     * @param bitrate     the bitrate the source states, or {@code null}
     */
    record Source(String kind, String provider, String urlTemplate, Integer bitrate) {
    }
}
