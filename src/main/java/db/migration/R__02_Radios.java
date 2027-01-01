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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The radio stations (F7): mp3quran's channels, as decided with the author on 2026-11-22 — recitation only
 * ({@value #DECISIONS}).
 *
 * <p>A <b>repeatable</b> migration, run after {@link R__01_Reciters} (their names keep that order) and again whenever a
 * catalogue file changes — the reciters included, since a station is linked to one of our reciters. Each run:
 * <ol>
 *   <li>reads every file and verifies it against {@link Catalogue#MANIFEST};</li>
 *   <li>checks: every channel of mp3quran's list has a decision, and every decision a channel — a channel added by
 *       mp3quran stops the run until it is decided; a kept channel answered with audio on the check day, has one
 *       https address in both lists, its reciter is in mp3quran's catalogue, its riwayah in mp3quran's list;</li>
 *   <li>writes the difference: stations added, changed or removed, by the station ids of the file (they never change).
 *       Names as mp3quran writes them; a channel of one of our reciters linked to him.</li>
 * </ol>
 */
public class R__02_Radios extends BaseJavaMigration {

    /** mp3quran's radios in Arabic. */
    static final String RADIOS_AR = "content/mp3quran/radios-ar.json";

    /** mp3quran's radios in English. */
    static final String RADIOS_EN = "content/mp3quran/radios-en.json";

    /** Our decision for every channel, with the station id of a kept one. */
    static final String DECISIONS = "content/reviewed/radios.csv";

    /** Every kept stream requested on the check day. */
    static final String CHECK = "content/reviewed/radio-check.csv";

    /** Raised when this code changes what it writes, so that Flyway runs it again. */
    private static final int CODE_VERSION = 1;

    /** Reads the JSON files. */
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** The catalogue's files, read once per run. */
    private Catalogue catalogue;

    /** Created by Flyway. */
    public R__02_Radios() {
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
        Map<Integer, JsonNode> ar = ContentFiles.byId(JSON.readTree(files.read(RADIOS_AR)).get("radios"));
        Map<Integer, JsonNode> en = ContentFiles.byId(JSON.readTree(files.read(RADIOS_EN)).get("radios"));
        Map<Integer, JsonNode> reciters = ContentFiles.byId(
                JSON.readTree(files.read(R__01_Reciters.RECITERS_AR)).get("reciters"));
        Map<Integer, JsonNode> riwayatAr = ContentFiles.byId(
                JSON.readTree(files.read(R__01_Reciters.RIWAYAT_AR)).get("riwayat"));
        Map<Integer, JsonNode> riwayatEn = ContentFiles.byId(
                JSON.readTree(files.read(R__01_Reciters.RIWAYAT_EN)).get("riwayat"));
        Map<Integer, Boolean> answered = new HashMap<>();
        for (String[] r : ContentFiles.csv(files.text(CHECK), 4)) {
            answered.put(Integer.parseInt(r[0]), r[1].equals("200") && r[3].startsWith("audio/"));
        }
        List<String[]> decisions = ContentFiles.csv(files.text(DECISIONS), 6);

        ContentFiles.check(ar.keySet().equals(en.keySet()), "the Arabic and English lists hold the same channels");
        Set<Integer> decided = new HashSet<>();
        for (String[] d : decisions) {
            ContentFiles.check(decided.add(Integer.parseInt(d[1])), "one decision per channel (" + d[1] + ")");
        }
        ContentFiles.check(decided.equals(ar.keySet()), "a decision for every channel of mp3quran's list, and no other");

        Connection connection = context.getConnection();
        Map<Integer, Integer> ourReciters = ourReciters(connection);
        List<Station> stations = new ArrayList<>();
        Set<Integer> stationIds = new HashSet<>();
        Set<Integer> riwayat = new TreeSet<>();
        for (String[] d : decisions) {
            int key = Integer.parseInt(d[1]);
            String kind = d[2];
            if (kind.equals("LEFT_OUT")) {
                ContentFiles.check(d[0].isBlank() && !d[5].isBlank(), "a channel left out has no station id and has its "
                        + "reason (" + key + ")");
                continue;
            }
            ContentFiles.check(kind.equals("RECITER") || kind.equals("RECITERS"), "a decision RECITER, RECITERS or "
                    + "LEFT_OUT (" + key + ")");
            int id = Integer.parseInt(d[0]);
            ContentFiles.check(id > 0 && stationIds.add(id), "one channel per station id (" + d[0] + ")");
            ContentFiles.check(Boolean.TRUE.equals(answered.get(key)), "channel " + key + " answered with audio on the "
                    + "check day");
            String url = ar.get(key).get("url").asString();
            ContentFiles.check(url.equals(en.get(key).get("url").asString()) && url.startsWith("https://"),
                    "channel " + key + " has one https address in both lists");
            Integer reciter = d[3].isBlank() ? null : Integer.parseInt(d[3]);
            ContentFiles.check(reciter == null || (kind.equals("RECITER") && reciters.containsKey(reciter)),
                    "the reciter of channel " + key + " is in mp3quran's catalogue");
            Integer riwayah = d[4].isBlank() ? null : Integer.parseInt(d[4]);
            if (riwayah != null) {
                riwayat.add(riwayah);
            }
            stations.add(new Station(id, key, kind, reciter == null ? null : ourReciters.get(reciter), riwayah,
                    ar.get(key).get("name").asString().strip(), en.get(key).get("name").asString().strip(), url));
        }
        ContentFiles.check(!stations.isEmpty(), "at least one station kept");

        R__01_Reciters.writeRiwayat(connection, riwayat, riwayatAr, riwayatEn);
        removeStations(connection, stationIds);
        writeStations(connection, stations);
        files.recordSources(connection, "RADIOS");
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
     * Removes the stations no longer kept, with their streams and the streams' health checks.
     *
     * @param connection the migration's connection
     * @param keep       the stations kept
     * @throws SQLException if a row cannot be removed
     */
    private static void removeStations(Connection connection, Set<Integer> keep) throws SQLException {
        Set<Integer> gone = new TreeSet<>();
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery("select pk_id from radio_station")) {
            while (rs.next()) {
                gone.add(rs.getInt(1));
            }
        }
        gone.removeAll(keep);
        if (gone.isEmpty()) {
            return;
        }
        Object[] array = gone.toArray();
        for (String sql : List.of(
                "delete from radio_stream_check where stream_id in (select pk_id from radio_stream where station_id = any (?))",
                "delete from radio_stream where station_id = any (?)",
                "delete from radio_station where pk_id = any (?)")) {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setArray(1, connection.createArrayOf("smallint", array));
                ps.executeUpdate();
            }
        }
    }

    /**
     * Inserts or updates the stations and their one stream each — only where they differ.
     *
     * @param connection the migration's connection
     * @param stations   the stations kept
     * @throws SQLException if a row is refused
     */
    private static void writeStations(Connection connection, List<Station> stations) throws SQLException {
        String station = "insert into radio_station (pk_id, provider, provider_key, kind, reciter_id, riwayah_id, name_ar, "
                + "name_en, country_code, broadcaster_url, sort_order) values (?, 'MP3QURAN', ?, ?, ?, ?, ?, ?, null, null, ?) "
                + "on conflict (pk_id) do update set provider_key = excluded.provider_key, kind = excluded.kind, "
                + "reciter_id = excluded.reciter_id, riwayah_id = excluded.riwayah_id, name_ar = excluded.name_ar, "
                + "name_en = excluded.name_en, sort_order = excluded.sort_order, updated_at = now() "
                + "where (radio_station.provider_key, radio_station.kind, radio_station.reciter_id, radio_station.riwayah_id, "
                + "radio_station.name_ar, radio_station.name_en, radio_station.sort_order) is distinct from "
                + "(excluded.provider_key, excluded.kind, excluded.reciter_id, excluded.riwayah_id, excluded.name_ar, "
                + "excluded.name_en, excluded.sort_order)";
        String stream = "insert into radio_stream (station_id, url, priority) values (?, ?, 1) "
                + "on conflict (station_id, priority) do update set url = excluded.url, updated_at = now() "
                + "where radio_stream.url is distinct from excluded.url";
        try (PreparedStatement ps = connection.prepareStatement(station);
             PreparedStatement pu = connection.prepareStatement(stream)) {
            for (Station s : stations) {
                ps.setShort(1, (short) s.id());
                ps.setInt(2, s.key());
                ps.setString(3, s.kind());
                if (s.reciterId() == null) {
                    ps.setNull(4, Types.SMALLINT);
                } else {
                    ps.setShort(4, s.reciterId().shortValue());
                }
                if (s.riwayahId() == null) {
                    ps.setNull(5, Types.SMALLINT);
                } else {
                    ps.setShort(5, s.riwayahId().shortValue());
                }
                ps.setString(6, s.nameAr());
                ps.setString(7, s.nameEn());
                ps.setShort(8, (short) s.id());
                ps.addBatch();
                pu.setShort(1, (short) s.id());
                pu.setString(2, s.url());
                pu.addBatch();
            }
            ps.executeBatch();
            pu.executeBatch();
        }
    }

    /**
     * Our reciters, by mp3quran's id.
     *
     * @param connection the migration's connection
     * @return mp3quran id → our id
     * @throws SQLException if it cannot be read
     */
    private static Map<Integer, Integer> ourReciters(Connection connection) throws SQLException {
        Map<Integer, Integer> map = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select mp3quran_id, pk_id from reciter")) {
            while (rs.next()) {
                map.put(rs.getInt(1), rs.getInt(2));
            }
        }
        return map;
    }

    /**
     * A station kept.
     *
     * @param id        our id, from the file — also its place in the list
     * @param key       mp3quran's channel id
     * @param kind      {@code RECITER} or {@code RECITERS}
     * @param reciterId our reciter, when the channel is one of them
     * @param riwayahId the riwayah, when the channel names it
     * @param nameAr    mp3quran's Arabic name
     * @param nameEn    mp3quran's English name
     * @param url       the stream
     */
    record Station(int id, int key, String kind, Integer reciterId, Integer riwayahId, String nameAr, String nameEn,
                   String url) {
    }
}
