package io.github.omarsherifsayed.tajweed.business.mosque.repository;

import io.github.omarsherifsayed.tajweed.business.mosque.entity.OsmMosqueCell;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reads the kept squares. */
public interface OsmMosqueCellRepository extends JpaRepository<OsmMosqueCell, Integer> {

    /**
     * A kept square.
     *
     * @param cell the square, {@code latIndex:lonIndex}
     * @return the square, when it was asked before
     */
    Optional<OsmMosqueCell> findByCell(String cell);
}
