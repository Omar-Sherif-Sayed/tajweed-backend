package io.github.omarsherifsayed.tajweed.business.mosque.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A mosque, as OpenStreetMap maps it.
 *
 * @param osmType   node, way or relation
 * @param osmId     OpenStreetMap's id (its page: openstreetmap.org/{type}/{id})
 * @param name      its name as mapped, or {@code null}
 * @param nameAr    its Arabic name as mapped, or {@code null}
 * @param latitude  latitude
 * @param longitude longitude
 */
@Schema(description = "A mosque from OpenStreetMap: its element, names and place.")
public record DtoMosque(String osmType, long osmId, String name, String nameAr, double latitude, double longitude) {
}
