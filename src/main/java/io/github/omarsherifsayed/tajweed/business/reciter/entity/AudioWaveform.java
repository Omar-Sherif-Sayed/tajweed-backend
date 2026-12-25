package io.github.omarsherifsayed.tajweed.business.reciter.entity;

import io.github.omarsherifsayed.tajweed.business.reciter.client.SurahLoudness;
import io.github.omarsherifsayed.tajweed.general.audit.AbstractAuditingEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;

/**
 * The loudness of one surah file of one recitation (table {@code audio_waveform}) — computed at run time, never content.
 * {@code updated_at} is when the file was last compared with its source.
 */
@Getter
@Entity
@Table(name = "audio_waveform")
public class AudioWaveform extends AbstractAuditingEntity {

    /** The primary key. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pk_id")
    private Long id;

    /** The recitation. */
    @Column(name = "recitation_id")
    private Short recitationId;

    /** The surah. */
    @Column(name = "surah_id")
    private Short surahId;

    /** The file it was read from. */
    @Column(name = "source_url")
    private String sourceUrl;

    /** The file's size then, or {@code null}. */
    @Column(name = "source_length")
    private Long sourceLength;

    /** The file's {@code ETag} then, or {@code null}. */
    @Column(name = "source_etag")
    private String sourceEtag;

    /** The decoded duration, in milliseconds. */
    @Column(name = "duration_ms")
    private Integer durationMs;

    /** How long one value lasts, in milliseconds. */
    @Column(name = "step_ms")
    private Short stepMs;

    /** The loudest sample of each step, one unsigned byte each. */
    @Column(name = "peaks")
    private byte[] peaks;

    /** When it was computed. */
    @Column(name = "computed_at")
    private Instant computedAt;

    /**
     * A surah whose loudness is about to be recorded.
     *
     * @param recitationId the recitation
     * @param surahId      the surah
     */
    public AudioWaveform(Short recitationId, Short surahId) {
        this.recitationId = recitationId;
        this.surahId = surahId;
    }

    /**
     * Records what was read of the file, in place of what was known.
     *
     * @param url      the file
     * @param loudness what was read
     * @param at       when
     */
    public void record(String url, SurahLoudness loudness, Instant at) {
        sourceUrl = url;
        sourceLength = loudness.length();
        sourceEtag = loudness.etag();
        durationMs = loudness.durationMs();
        stepMs = loudness.stepMs();
        peaks = loudness.peaks();
        computedAt = at;
    }

    /**
     * For JPA only.
     */
    protected AudioWaveform() {
        // filled by Hibernate
    }
}
