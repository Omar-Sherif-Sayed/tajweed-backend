package io.github.omarsherifsayed.tajweed.business.mosque.entity;

import io.github.omarsherifsayed.tajweed.general.audit.AbstractAuditingEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

/** A half-degree square asked from Overpass, with how many mosques it has and when it was asked. */
@Getter
@Entity
@Immutable
@Table(name = "osm_mosque_cell")
public class OsmMosqueCell extends AbstractAuditingEntity {

    /** The row's id. */
    @Id
    @Column(name = "pk_id")
    private Integer id;

    /** The square, {@code latIndex:lonIndex} — its south-west corner times two. */
    @Column(name = "cell", nullable = false, length = 16)
    private String cell;

    /** How many mosques it has. */
    @Column(name = "mosque_count", nullable = false)
    private Integer mosqueCount;

    /** When Overpass was asked. */
    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    /** For Hibernate. */
    protected OsmMosqueCell() {
        // filled by Hibernate
    }
}
