package db.migration;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adds the reciters the author asked for on 2026-12-01 ({@value #ADDED}): every mp3quran moshaf of each, from the same
 * checksummed mp3quran catalogue as {@link V1_3_1__ImportRecitations} (mp3quran's lists of 2026-12-01 were byte for
 * byte the same), with the same checks — every surah file answered with audio ({@value #AUDIO_CHECK}), the timings of
 * every Hafs moshaf that has them checked against the Tanzil ayah count ({@value #TIMINGS_MANIFEST}), EveryAyah folders
 * as fallbacks only where measured to be the same recording, otherwise their own recitation. A reciter not yet in the
 * catalogue is added after the last one, with mp3quran's names.
 */
public class V1_11_1__AddReciters extends BaseJavaMigration {

    /** The selection of 2026-12-01. */
    static final String ADDED = "content/reviewed/recitations-2026-12-01.csv";

    /** Its SHA-256. */
    static final String ADDED_SHA256 = "e7286c92450f5fff7fdef72d2f86417e904b76e8d1e9f751b374e82d1e45ed8c";

    /** The audio check of the selection (HEAD of every file, 2026-12-01). */
    static final String AUDIO_CHECK = "content/reviewed/audio-check-2026-12-01.csv";

    /** Its SHA-256. */
    static final String AUDIO_CHECK_SHA256 = "8b0e386e07481e2e98be3f51832350059226e719720b19edc202e67add3d966d";

    /** The SHA-256 of every timing file fetched on 2026-12-01 (moshafs 5, 12, 61, 122, 217). */
    static final String TIMINGS_MANIFEST = "content/mp3quran/timings/SHA256SUMS-2026-12-01";

    /** Its SHA-256. */
    static final String TIMINGS_MANIFEST_SHA256 = "b5fc9cd7a26e3ff24df0a1d2f7ee887384ad5d8d3acd65c011f108410e0076d9";

    /** Reads the catalogues. */
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** The selection file read by this migration. */
    private final String added;

    /** Its SHA-256. */
    private final String addedSha256;

    /** The audio check of the selection. */
    private final String audioCheck;

    /** Its SHA-256. */
    private final String audioCheckSha256;

    /** The manifest of the timing files of the selection. */
    private final String timingsManifest;

    /** Its SHA-256. */
    private final String timingsManifestSha256;

    /** The end of the {@code content_source} codes, e.g. {@code 2026_12_01}. */
    private final String code;

    /** The date said in the {@code content_source} names, e.g. {@code 2026-12-01}. */
    private final String label;

    /** The timed moshafs, as said in the {@code content_source} name of the timings. */
    private final String moshafs;

    /** When the files were obtained. */
    private final LocalDate obtained;

    /** Creates the migration of 2026-12-01. */
    public V1_11_1__AddReciters() {
        this(new String[] {ADDED, ADDED_SHA256, AUDIO_CHECK, AUDIO_CHECK_SHA256, TIMINGS_MANIFEST,
            TIMINGS_MANIFEST_SHA256, "2026_12_01", "2026-12-01", "5, 12, 61, 122, 217"}, LocalDate.of(2026, 12, 1));
    }

    /**
     * Creates a later addition of reciters that reads its own files with the same checks.
     *
     * @param files    the selection, its SHA-256, the audio check, its SHA-256, the timings manifest, its SHA-256, the
     *                 end of the source codes, the date said in the source names, and the timed moshafs said there
     * @param obtained when the files were obtained
     */
    protected V1_11_1__AddReciters(String[] files, LocalDate obtained) {
        this.added = files[0];
        this.addedSha256 = files[1];
        this.audioCheck = files[2];
        this.audioCheckSha256 = files[3];
        this.timingsManifest = files[4];
        this.timingsManifestSha256 = files[5];
        this.code = files[6];
        this.label = files[7];
        this.moshafs = files[8];
        this.obtained = obtained;
    }

    /**
     * Verifies, checks and adds.
     *
     * @param context Flyway's context, giving the connection of this migration's transaction
     * @throws Exception if a file is changed or a check fails — the migration is rolled back
     */
    @Override
    public void migrate(Context context) throws Exception {
        JsonNode recitersAr = JSON.readTree(V1_1_1__ImportQuranText.read(V1_3_1__ImportRecitations.RECITERS_AR,
                V1_3_1__ImportRecitations.RECITERS_AR_SHA256));
        JsonNode recitersEn = JSON.readTree(V1_1_1__ImportQuranText.read(V1_3_1__ImportRecitations.RECITERS_EN,
                V1_3_1__ImportRecitations.RECITERS_EN_SHA256));
        JsonNode riwayatAr = JSON.readTree(V1_1_1__ImportQuranText.read(V1_3_1__ImportRecitations.RIWAYAT_AR,
                V1_3_1__ImportRecitations.RIWAYAT_AR_SHA256));
        JsonNode riwayatEn = JSON.readTree(V1_1_1__ImportQuranText.read(V1_3_1__ImportRecitations.RIWAYAT_EN,
                V1_3_1__ImportRecitations.RIWAYAT_EN_SHA256));
        JsonNode reads = JSON.readTree(V1_1_1__ImportQuranText.read(V1_3_1__ImportRecitations.TIMING_READS,
                V1_3_1__ImportRecitations.TIMING_READS_SHA256));
        JsonNode everyAyah = JSON.readTree(V1_1_1__ImportQuranText.read(V1_3_1__ImportRecitations.EVERYAYAH,
                V1_3_1__ImportRecitations.EVERYAYAH_SHA256));
        List<String[]> rows = V1_3_1__ImportRecitations.csv(V1_3_1__ImportRecitations.text(added, addedSha256), 10);
        Map<String, Boolean> audio = V1_3_1__ImportRecitations.audioCheck(
                V1_3_1__ImportRecitations.text(audioCheck, audioCheckSha256));
        Map<String, String> manifest = V1_3_1__ImportRecitations.manifest(
                V1_3_1__ImportRecitations.text(timingsManifest, timingsManifestSha256));

        Map<Integer, JsonNode> reciterAr = V1_3_1__ImportRecitations.byId(recitersAr.get("reciters"));
        Map<Integer, JsonNode> reciterEn = V1_3_1__ImportRecitations.byId(recitersEn.get("reciters"));
        Map<Integer, JsonNode> riwayahAr = V1_3_1__ImportRecitations.byId(riwayatAr.get("riwayat"));
        Map<Integer, JsonNode> riwayahEn = V1_3_1__ImportRecitations.byId(riwayatEn.get("riwayat"));
        Set<Integer> timed = new HashSet<>();
        for (JsonNode r : reads) {
            timed.add(r.get("id").asInt());
        }
        Map<String, JsonNode> folders = new HashMap<>();
        for (Map.Entry<String, JsonNode> e : everyAyah.properties()) {
            if (e.getValue().has("subfolder")) {
                folders.put(e.getValue().get("subfolder").asString(), e.getValue());
            }
        }

        Connection connection = context.getConnection();
        int nextRecitation = max(connection, "recitation") + 1;
        int nextReciter = max(connection, "reciter") + 1;
        List<V1_3_1__ImportRecitations.Recitation> added = new ArrayList<>();
        for (String[] row : rows) {
            check(Integer.parseInt(row[0]) == nextRecitation++, "the ids follow the last recitation (row " + row[0] + ")");
            int mp3quranId = Integer.parseInt(row[1]);
            check(reciterAr.containsKey(mp3quranId) && reciterEn.containsKey(mp3quranId), "mp3quran reciter " + mp3quranId);
            Integer reciterId = reciterId(connection, mp3quranId);
            if (reciterId == null) {
                reciterId = nextReciter++;
                insertReciter(connection, reciterId, mp3quranId, reciterAr.get(mp3quranId), reciterEn.get(mp3quranId));
            }
            V1_3_1__ImportRecitations.Recitation r = row[2].equals("MP3QURAN")
                    ? V1_3_1__ImportRecitations.fromMp3quran(row, reciterAr.get(mp3quranId), reciterEn.get(mp3quranId),
                            riwayahAr, audio, timed)
                    : V1_3_1__ImportRecitations.fromEveryAyah(row, folders, audio);
            check(r.riwayahId == V1_3_1__ImportRecitations.HAFS || allowsOtherRiwayat(),
                    "every recitation added is Hafs (row " + row[0] + ")");
            r.reciterId = reciterId;
            for (String folder : V1_3_1__ImportRecitations.split(row[8])) {
                r.sources.add(V1_3_1__ImportRecitations.everyAyahSource(folder, folders, audio));
            }
            added.add(r);
        }
        Set<Integer> newRiwayat = new HashSet<>();
        for (V1_3_1__ImportRecitations.Recitation r : added) {
            if (!exists(connection, "riwayah", r.riwayahId)) {
                newRiwayat.add(r.riwayahId);
            }
        }
        V1_3_1__ImportRecitations.insertRiwayat(connection, newRiwayat, riwayahAr, riwayahEn);
        V1_3_1__ImportRecitations.insertRecitations(connection, added,
                V1_3_1__ImportRecitations.ayahCounts(connection), manifest, exclusions());
        insertSources(connection);
    }

    /**
     * Whether recitations of another riwayah than Hafs may be added — as listening only, with their riwayah said
     * plainly and no timings (rule §6.7 of the documentation repository; the author's decision of 2026-11-22).
     *
     * @return {@code false} here: the selection of 1.11.1 is Hafs only
     */
    protected boolean allowsOtherRiwayat() {
        return false;
    }

    /**
     * The reviewed timing files that fail the checks and are left out, as {@code "read|surah"} or {@code "read|*"} —
     * the form of {@code timing-exclusions.csv}.
     *
     * @return none here: every timing file of 1.11.1 passes
     * @throws java.io.IOException if a subclass's exclusions file cannot be read
     */
    protected Set<String> exclusions() throws java.io.IOException {
        return Set.of();
    }

    /**
     * More reviewed files of a later addition to record in {@code content_source}.
     *
     * @return rows of code, name, resource path, SHA-256, licence and link; none here
     */
    protected String[][] extraSources() {
        return new String[0][];
    }

    /**
     * Records the new files in {@code content_source}.
     *
     * @param connection the migration's connection
     * @throws SQLException if a row is refused
     */
    private void insertSources(Connection connection) throws SQLException {
        String sql = "insert into content_source (code, name, resource_path, sha256, licence, source_url, obtained_on) "
                + "values (?, ?, ?, ?, ?, ?, ?)";
        String[][] rows = {
            {"RECITATIONS_" + code, "Reciters added on " + label + " (tajweed-backend)", added, addedSha256,
                "MIT (this project)", "https://github.com/Omar-Sherif-Sayed/tajweed-backend"},
            {"AUDIO_CHECK_" + code, "Audio check of the reciters added on " + label, audioCheck,
                audioCheckSha256, "MIT (this project)", "https://github.com/Omar-Sherif-Sayed/tajweed-backend"},
            {"MP3QURAN_TIMINGS_" + code, "mp3quran.net ayah timings of moshafs " + moshafs, timingsManifest,
                timingsManifestSha256, "mp3quran.net: any material may be used (mp3quran.net/ar/privacy)",
                "https://www.mp3quran.net/api/v3/ayat_timing"},
        };
        List<String[]> all = new ArrayList<>(List.of(rows));
        all.addAll(List.of(extraSources()));
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (String[] r : all) {
                for (int i = 0; i < 6; i++) {
                    ps.setString(i + 1, r[i]);
                }
                ps.setDate(7, Date.valueOf(obtained));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Adds a reciter with mp3quran's names.
     *
     * @param connection the migration's connection
     * @param id         our id
     * @param mp3quranId mp3quran's id
     * @param ar         the reciter in mp3quran's Arabic catalogue
     * @param en         the reciter in mp3quran's English catalogue
     * @throws SQLException if the row is refused
     */
    private static void insertReciter(Connection connection, int id, int mp3quranId, JsonNode ar, JsonNode en)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "insert into reciter (pk_id, name_ar, name_en, mp3quran_id) values (?, ?, ?, ?)")) {
            ps.setShort(1, (short) id);
            ps.setString(2, ar.get("name").asString().strip());
            ps.setString(3, en.get("name").asString().strip().replaceAll("\\s+", " "));
            ps.setInt(4, mp3quranId);
            ps.executeUpdate();
        }
    }

    /**
     * Our id of an mp3quran reciter already in the catalogue.
     *
     * @param connection the migration's connection
     * @param mp3quranId mp3quran's id
     * @return our id, or {@code null} when the reciter is new
     * @throws SQLException if the query fails
     */
    private static Integer reciterId(Connection connection, int mp3quranId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("select pk_id from reciter where mp3quran_id = ?")) {
            ps.setInt(1, mp3quranId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    /**
     * Whether a row exists.
     *
     * @param connection the migration's connection
     * @param table      {@code riwayah}
     * @param id         its {@code pk_id}
     * @return {@code true} when the row is there
     * @throws SQLException if the query fails
     */
    private static boolean exists(Connection connection, String table, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("select 1 from " + table + " where pk_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * The largest id of a table.
     *
     * @param connection the migration's connection
     * @param table      {@code recitation} or {@code reciter}
     * @return the largest {@code pk_id}, or 0
     * @throws SQLException if the query fails
     */
    private static int max(Connection connection, String table) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("select coalesce(max(pk_id), 0) from " + table);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /**
     * Stops the migration when a condition does not hold.
     *
     * @param condition what must be true
     * @param what      what was checked
     */
    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("Reciter addition stopped — check failed: " + what);
        }
    }
}
