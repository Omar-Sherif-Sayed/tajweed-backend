package io.github.omarsherifsayed.tajweed.business.reciter.repository;

import io.github.omarsherifsayed.tajweed.business.reciter.entity.AudioWaveform;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads and writes the surah files' loudness.
 */
public interface AudioWaveformRepository extends JpaRepository<AudioWaveform, Long> {

    /**
     * The loudness of one surah of a recitation.
     *
     * @param recitationId the recitation
     * @param surahId      the surah
     * @return the row, when it was computed
     */
    Optional<AudioWaveform> findByRecitationIdAndSurahId(Short recitationId, Short surahId);

    /**
     * Notes that a file was compared with its source and has not changed.
     *
     * @param id the row
     * @param at when
     */
    @Transactional
    @Modifying
    @Query("update AudioWaveform w set w.updatedAt = :at where w.id = :id")
    void markUnchanged(Long id, Instant at);
}
