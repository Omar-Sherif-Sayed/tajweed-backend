package io.github.omarsherifsayed.tajweed.business.mosque.repository;

import io.github.omarsherifsayed.tajweed.business.mosque.entity.OsmMosque;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reads the kept mosques. */
public interface OsmMosqueRepository extends JpaRepository<OsmMosque, Integer> {

    /**
     * The mosques of a square.
     *
     * @param cellId the square's row id
     * @return its mosques, in a stable order
     */
    List<OsmMosque> findByCellIdOrderByOsmTypeAscOsmIdAsc(Integer cellId);
}
