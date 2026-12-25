package io.github.omarsherifsayed.tajweed.business.reciter.service.impl;

import io.github.omarsherifsayed.tajweed.business.reciter.client.WaveformProperties;
import io.github.omarsherifsayed.tajweed.business.reciter.entity.AudioSource;
import io.github.omarsherifsayed.tajweed.business.reciter.entity.AudioWaveform;
import io.github.omarsherifsayed.tajweed.business.reciter.enums.AudioProvider;
import io.github.omarsherifsayed.tajweed.business.reciter.enums.AudioSourceKind;
import io.github.omarsherifsayed.tajweed.business.reciter.enums.WaveformStatus;
import io.github.omarsherifsayed.tajweed.business.reciter.repository.AudioSourceRepository;
import io.github.omarsherifsayed.tajweed.business.reciter.repository.AudioWaveformRepository;
import io.github.omarsherifsayed.tajweed.business.reciter.repository.RecitationRepository;
import io.github.omarsherifsayed.tajweed.business.reciter.repository.RecitationSurahRepository;
import io.github.omarsherifsayed.tajweed.business.reciter.schema.response.DtoSurahWaveform;
import io.github.omarsherifsayed.tajweed.business.reciter.service.SurahWaveformService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Serves the kept loudness, and asks {@link WaveformQueue} for what is missing or old.
 *
 * <p>Only mp3quran's surah files are read (within its terms); EveryAyah's are not, until it answers (streaming only — the
 * author, 2026-11-22).
 */
@Service
@RequiredArgsConstructor
public class SurahWaveformServiceImpl implements SurahWaveformService {

    /** Reads the recitations. */
    private final RecitationRepository recitationRepository;

    /** Reads which surahs a recitation holds. */
    private final RecitationSurahRepository recitationSurahRepository;

    /** Reads the audio sources. */
    private final AudioSourceRepository audioSourceRepository;

    /** Reads what is kept. */
    private final AudioWaveformRepository audioWaveformRepository;

    /** Reads the files, one at a time. */
    private final WaveformQueue queue;

    /** When a file is compared again. */
    private final WaveformProperties properties;

    /** The time. */
    private final Clock clock;

    /**
     * {@inheritDoc}
     *
     * @param recitationId the recitation
     * @param surahNumber  the surah
     * @return the values, or whether to ask again
     */
    @Override
    public DtoSurahWaveform getWaveform(int recitationId, int surahNumber) {
        if (recitationId < 1 || recitationId > Short.MAX_VALUE || !recitationRepository.existsById((short) recitationId)) {
            throw new BaseException(ErrorCode.NOT_FOUND_RECITATION);
        }
        short recitation = (short) recitationId;
        short surah = (short) surahNumber;
        Optional<AudioWaveform> kept = audioWaveformRepository.findByRecitationIdAndSurahId(recitation, surah);
        if (kept.isPresent()) {
            AudioWaveform waveform = kept.get();
            if (waveform.getUpdatedAt().plus(properties.recheckAfter()).isBefore(clock.instant())) {
                surahFile(recitation, surah).ifPresent(url -> queue.request(recitation, surah, url));
            }
            return new DtoSurahWaveform(WaveformStatus.READY, waveform.getDurationMs(), (int) waveform.getStepMs(),
                    waveform.getPeaks());
        }
        return DtoSurahWaveform.without(surahFile(recitation, surah)
                .map(url -> queue.request(recitation, surah, url))
                .orElse(WaveformStatus.UNAVAILABLE));
    }

    /**
     * The surah's file at mp3quran.
     *
     * @param recitation the recitation
     * @param surah      the surah
     * @return its address, or empty when the recitation has no such file
     */
    private Optional<String> surahFile(short recitation, short surah) {
        if (!recitationSurahRepository.existsByRecitationIdAndSurahId(recitation, surah)) {
            return Optional.empty();
        }
        return audioSourceRepository.findByRecitationIdOrderByPriorityAsc(recitation).stream()
                .filter(s -> s.getKind() == AudioSourceKind.SURAH_FILE && s.getProvider() == AudioProvider.MP3QURAN)
                .map(AudioSource::getUrlTemplate)
                .map(template -> template.replace("{surah}", "%03d".formatted(surah)))
                .findFirst();
    }
}
