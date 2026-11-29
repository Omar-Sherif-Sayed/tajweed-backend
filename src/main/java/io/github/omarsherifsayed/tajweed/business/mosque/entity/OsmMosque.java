package io.github.omarsherifsayed.tajweed.business.mosque.entity;

import io.github.omarsherifsayed.tajweed.general.audit.AbstractAuditingEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

/** A mosque as OpenStreetMap maps it: its element, names and place (the centre of a building's outline). */
@Getter
@Entity
@Immutable
@Table(name = "osm_mosque")
public class OsmMosque extends AbstractAuditingEntity {

    /** The row's id. */
    @Id
    @Column(name = "pk_id")
    private Integer id;

    /** The square it lies in. */
    @Column(name = "cell_id", nullable = false)
    private Integer cellId;

    /** OpenStreetMap's element type: node, way or relation. */
    @Column(name = "osm_type", nullable = false, length = 8)
    private String osmType;

    /** OpenStreetMap's id of the element. */
    @Column(name = "osm_id", nullable = false)
    private Long osmId;

    /** Its name as mapped ({@code name}), or {@code null}. */
    @Column(name = "name", length = 300)
    private String name;

    /** Its Arabic name as mapped ({@code name:ar}), or {@code null}. */
    @Column(name = "name_ar", length = 300)
    private String nameAr;

    /** Latitude. */
    @Column(name = "latitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    /** Longitude. */
    @Column(name = "longitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    /** When the element was last edited in OpenStreetMap, or {@code null}. */
    @Column(name = "osm_timestamp")
    private Instant osmTimestamp;

    /** When it was read from Overpass. */
    @Column(name = "imported_at", nullable = false)
    private Instant importedAt;

    /** For Hibernate. */
    protected OsmMosque() {
        // filled by Hibernate
    }
}
