package io.github.omarsherifsayed.tajweed.business.mosque.service.impl;

import io.github.omarsherifsayed.tajweed.business.mosque.client.OsmProperties;
import io.github.omarsherifsayed.tajweed.business.mosque.client.OverpassClient;
import io.github.omarsherifsayed.tajweed.business.mosque.entity.OsmMosque;
import io.github.omarsherifsayed.tajweed.business.mosque.entity.OsmMosqueCell;
import io.github.omarsherifsayed.tajweed.business.mosque.repository.OsmMosqueCellRepository;
import io.github.omarsherifsayed.tajweed.business.mosque.repository.OsmMosqueRepository;
import io.github.omarsherifsayed.tajweed.business.mosque.schema.response.DtoMosque;
import io.github.omarsherifsayed.tajweed.business.mosque.schema.response.DtoMosqueCell;
import io.github.omarsherifsayed.tajweed.business.mosque.service.MosqueCell;
import io.github.omarsherifsayed.tajweed.business.mosque.service.MosqueRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Serves a square's mosques. Overpass is asked one query at a time for the whole app, at most
 * {@link OsmProperties#dailyCap()} times a UTC day, and each square at most once per {@link OsmProperties#refreshAfter()}.
 * An element whose centre lies outside the square is left to its own square (a building on the edge is asked by both),
 * so every mosque is kept once. The editors' user names and ids are never read into a row.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MosqueRetrievalServiceImpl implements MosqueRetrievalService {

    /** The kept squares. */
    private final OsmMosqueCellRepository cellRepository;

    /** The kept mosques. */
    private final OsmMosqueRepository mosqueRepository;

    /** Overpass. */
    private final OverpassClient overpass;

    /** The settings. */
    private final OsmProperties properties;

    /** Writes a square and its mosques. */
    private final JdbcTemplate jdbc;

    /** One transaction for a square's rows. */
    private final TransactionTemplate transaction;

    /** The time. */
    private final Clock clock;

    /** Reads Overpass's answers. */
    private final JsonMapper json = JsonMapper.builder().build();

    /** One Overpass query at a time, for the whole app. */
    private final ReentrantLock asking = new ReentrantLock();

    /** The UTC day of {@link #asked}. */
    private LocalDate askedDay = LocalDate.MIN;

    /** How many queries were sent that day. */
    private int asked;

    /**
     * {@inheritDoc}
     *
     * @param cell the square
     * @return the square and its mosques
     */
    @Override
    public DtoMosqueCell getCell(String cell) {
        MosqueCell square = MosqueCell.parse(cell);
        if (square == null) {
            throw new BaseException(ErrorCode.INVALID_MOSQUE_CELL);
        }
        Optional<OsmMosqueCell> kept = cellRepository.findByCell(square.key());
        if (kept.isPresent() && isFresh(kept.get())) {
            return answer(square, kept.get());
        }
        asking.lock();
        try {
            kept = cellRepository.findByCell(square.key());
            if (kept.isPresent() && isFresh(kept.get())) {
                return answer(square, kept.get());
            }
            if (properties.enabled() && mayAsk()) {
                try {
                    fetch(square);
                    return answer(square, cellRepository.findByCell(square.key()).orElseThrow());
                } catch (RuntimeException e) {
                    log.warn("Overpass not read for square {}: {}", square.key(), e.getClass().getSimpleName());
                }
            }
        } finally {
            asking.unlock();
        }
        return kept.map(c -> answer(square, c)).orElseThrow(() -> new BaseException(ErrorCode.UNAVAILABLE_MOSQUES));
    }

    /**
     * Whether a kept square is young enough to serve without asking again.
     *
     * @param c the kept square
     * @return {@code true} when fresh
     */
    private boolean isFresh(OsmMosqueCell c) {
        return c.getFetchedAt().plus(properties.refreshAfter()).isAfter(clock.instant());
    }

    /**
     * Counts a query against the day's cap.
     *
     * @return {@code true} when one more may be sent today
     */
    private boolean mayAsk() {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        if (!today.equals(askedDay)) {
            askedDay = today;
            asked = 0;
        }
        if (asked >= properties.dailyCap()) {
            log.warn("Overpass daily cap of {} reached", properties.dailyCap());
            return false;
        }
        asked++;
        return true;
    }

    /**
     * Asks Overpass for a square's mosques and replaces the kept square with the answer, in one transaction.
     *
     * @param square the square
     */
    private void fetch(MosqueCell square) {
        String query = String.format(Locale.ROOT,
                "[out:json][timeout:90];nwr[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"]"
                        + "(%s,%s,%s,%s);out center meta;",
                square.south(), square.west(), square.north(), square.east());
        JsonNode elements = json.readTree(overpass.interpret("data=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .path("elements");
        Instant now = clock.instant();
        List<Object[]> rows = new ArrayList<>();
        for (JsonNode e : elements) {
            String type = e.path("type").asString("");
            JsonNode place = "node".equals(type) ? e : e.path("center");
            if (!List.of("node", "way", "relation").contains(type) || !place.has("lat") || !place.has("lon")) {
                continue;
            }
            double lat = place.path("lat").asDouble();
            double lon = place.path("lon").asDouble();
            if (!MosqueCell.of(lat, lon).equals(square)) {
                continue;
            }
            JsonNode tags = e.path("tags");
            String stamp = e.path("timestamp").asString("");
            rows.add(new Object[] {type, e.path("id").asLong(), text(tags, "name"), text(tags, "name:ar"), lat, lon,
                    stamp.isEmpty() ? null : Timestamp.from(Instant.parse(stamp)), Timestamp.from(now)});
        }
        transaction.executeWithoutResult(status -> {
            jdbc.update("DELETE FROM osm_mosque_cell WHERE cell = ?", square.key());
            Integer cellId = jdbc.queryForObject("INSERT INTO osm_mosque_cell (cell, mosque_count, fetched_at) "
                    + "VALUES (?, ?, ?) RETURNING pk_id", Integer.class, square.key(), rows.size(), Timestamp.from(now));
            for (Object[] r : rows) {
                jdbc.update("DELETE FROM osm_mosque WHERE osm_type = ? AND osm_id = ?", r[0], r[1]);
                jdbc.update("INSERT INTO osm_mosque (cell_id, osm_type, osm_id, name, name_ar, latitude, longitude, "
                        + "osm_timestamp, imported_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        cellId, r[0], r[1], r[2], r[3], r[4], r[5], r[6], r[7]);
            }
        });
        log.info("Overpass square {}: {} mosques", square.key(), rows.size());
    }

    /**
     * A tag's value, trimmed and cut to the column's length.
     *
     * @param tags the element's tags
     * @param key  the tag
     * @return its value, or {@code null}
     */
    private static String text(JsonNode tags, String key) {
        String v = tags.path(key).asString("").strip();
        return v.isEmpty() ? null : v.length() > 300 ? v.substring(0, 300) : v;
    }

    /**
     * The answer for a kept square.
     *
     * @param square the square
     * @param kept   its row
     * @return the answer
     */
    private DtoMosqueCell answer(MosqueCell square, OsmMosqueCell kept) {
        List<DtoMosque> mosques = mosqueRepository.findByCellIdOrderByOsmTypeAscOsmIdAsc(kept.getId()).stream()
                .map(MosqueRetrievalServiceImpl::toDto).toList();
        return new DtoMosqueCell(square.key(), square.south(), square.west(), square.north(), square.east(),
                kept.getFetchedAt(), mosques, DtoMosqueCell.OSM);
    }

    /**
     * A mosque as the clients see it.
     *
     * @param m the row
     * @return the answer
     */
    private static DtoMosque toDto(OsmMosque m) {
        return new DtoMosque(m.getOsmType(), m.getOsmId(), m.getName(), m.getNameAr(), m.getLatitude().doubleValue(),
                m.getLongitude().doubleValue());
    }
}
