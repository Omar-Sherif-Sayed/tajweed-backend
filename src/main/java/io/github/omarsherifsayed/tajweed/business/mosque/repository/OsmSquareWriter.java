package io.github.omarsherifsayed.tajweed.business.mosque.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Writes a square of the map with its mosques; the caller opens the transaction.
 */
@Repository
@RequiredArgsConstructor
public class OsmSquareWriter {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * Puts a square in place of the one kept.
     *
     * @param square  its name
     * @param mosques its mosques
     * @param now     when it was asked for
     */
    public void replace(String square, List<Mosque> mosques, Instant now) {
        jdbc.update("DELETE FROM osm_mosque_cell WHERE cell = ?", square);
        Integer cellId = jdbc.queryForObject("INSERT INTO osm_mosque_cell (cell, mosque_count, fetched_at) "
                + "VALUES (?, ?, ?) RETURNING pk_id", Integer.class, square, mosques.size(), Timestamp.from(now));
        for (Mosque m : mosques) {
            jdbc.update("DELETE FROM osm_mosque WHERE osm_type = ? AND osm_id = ?", m.type(), m.id());
            jdbc.update("INSERT INTO osm_mosque (cell_id, osm_type, osm_id, name, name_ar, latitude, longitude, "
                    + "osm_timestamp, imported_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)", cellId, m.type(), m.id(), m.name(), m.nameAr(),
                    m.latitude(), m.longitude(), m.changedAt() == null ? null : Timestamp.from(m.changedAt()), Timestamp.from(now));
        }
    }

    /**
     * A mosque of the map.
     *
     * @param type      what it is on the map: a point, a line or a group of them
     * @param id        its number there
     * @param name      its name, or {@code null}
     * @param nameAr    its Arabic name, or {@code null}
     * @param latitude  its latitude
     * @param longitude its longitude
     * @param changedAt when it was last changed on the map, or {@code null}
     */
    public record Mosque(String type, long id, String name, String nameAr, double latitude, double longitude, Instant changedAt) {
    }
}
