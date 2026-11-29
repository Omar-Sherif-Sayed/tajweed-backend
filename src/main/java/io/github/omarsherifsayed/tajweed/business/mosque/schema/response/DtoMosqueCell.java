package io.github.omarsherifsayed.tajweed.business.mosque.schema.response;

import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * The mosques of a half-degree square. The client asks for the squares around the visitor and measures the distances
 * itself, so the server never learns the visitor's place.
 *
 * @param cell      the square, {@code latIndex:lonIndex} (its south-west corner times two)
 * @param south     its southern edge
 * @param west      its western edge
 * @param north     its northern edge
 * @param east      its eastern edge
 * @param fetchedAt when OpenStreetMap was asked
 * @param mosques   its mosques
 * @param credit    © OpenStreetMap contributors, and the ODbL under which this data is offered
 */
@Schema(description = "The mosques of a half-degree square, from OpenStreetMap (ODbL).")
public record DtoMosqueCell(String cell, double south, double west, double north, double east, Instant fetchedAt,
                            List<DtoMosque> mosques, DtoCredit credit) {

    /** OpenStreetMap's credit and the licence of this data (osmfoundation.org attribution guidelines). */
    public static final DtoCredit OSM = new DtoCredit("© OpenStreetMap contributors",
            "https://www.openstreetmap.org/copyright",
            "Open Database License (ODbL) 1.0 — this data, derived from OpenStreetMap, is offered under the same licence.");
}
