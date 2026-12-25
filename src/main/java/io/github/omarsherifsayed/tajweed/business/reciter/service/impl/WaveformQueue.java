package io.github.omarsherifsayed.tajweed.business.reciter.service.impl;

import io.github.omarsherifsayed.tajweed.business.reciter.client.SurahAudioReader;
import io.github.omarsherifsayed.tajweed.business.reciter.client.SurahLoudness;
import io.github.omarsherifsayed.tajweed.business.reciter.client.WaveformProperties;
import io.github.omarsherifsayed.tajweed.business.reciter.entity.AudioWaveform;
import io.github.omarsherifsayed.tajweed.business.reciter.enums.WaveformStatus;
import io.github.omarsherifsayed.tajweed.business.reciter.repository.AudioWaveformRepository;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Reads the surah files that visitors play, <b>one at a time</b> unless the settings say otherwise, so that neither mp3quran nor this server is burdened. A
 * surah waits in the queue once however many ask for it; one that failed is left alone for a while.
 */
@Slf4j
@Component
public class WaveformQueue {

    /** Reads a file's loudness. */
    private final SurahAudioReader reader;

    /** Keeps it. */
    private final AudioWaveformRepository repository;

    /** The settings. */
    private final WaveformProperties properties;

    /** The time. */
    private final Clock clock;

    /** The thread that reads (or a few), and the files that wait. */
    private final ThreadPoolExecutor worker;

    /** The surahs waiting or being read. */
    private final Set<SurahKey> waiting = ConcurrentHashMap.newKeySet();

    /** The surahs that failed, and when. */
    private final Map<SurahKey, Instant> failed = new ConcurrentHashMap<>();

    /**
     * One surah of one recitation.
     *
     * @param recitation the recitation
     * @param surah      the surah
     */
    private record SurahKey(short recitation, short surah) {
    }

    /**
     * Creates the queue; its threads start with the first files.
     *
     * @param reader     reads a file's loudness
     * @param repository keeps it
     * @param properties the settings
     * @param clock      the time
     */
    public WaveformQueue(SurahAudioReader reader, AudioWaveformRepository repository, WaveformProperties properties,
                         Clock clock) {
        this.reader = reader;
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
        this.worker = new ThreadPoolExecutor(properties.parallel(), properties.parallel(), 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(properties.queueCapacity()),
                Thread.ofPlatform().name("waveform-", 1).daemon().factory());
    }

    /**
     * Asks for a surah's file to be read.
     *
     * @param recitation the recitation
     * @param surah      the surah
     * @param url        its file
     * @return {@code COMPUTING}, or {@code UNAVAILABLE} when reading is off, ffmpeg is missing or it failed lately
     */
    WaveformStatus request(short recitation, short surah, String url) {
        SurahKey key = new SurahKey(recitation, surah);
        if (!properties.enabled() || !reader.isAvailable() || failedLately(key)) {
            return WaveformStatus.UNAVAILABLE;
        }
        if (waiting.add(key)) {
            try {
                worker.execute(() -> run(key, url));
            } catch (RejectedExecutionException e) {
                // The queue is full: the client asks again in a little while anyway.
                waiting.remove(key);
            }
        }
        return WaveformStatus.COMPUTING;
    }

    /**
     * Reads one file and keeps its loudness.
     *
     * @param key the surah
     * @param url its file
     */
    private void run(SurahKey key, String url) {
        long started = System.nanoTime();
        try {
            Optional<AudioWaveform> kept = repository.findByRecitationIdAndSurahId(key.recitation(), key.surah());
            boolean sameUrl = kept.isPresent() && kept.get().getSourceUrl().equals(url);
            Optional<SurahLoudness> read = reader.read(url, sameUrl ? kept.get().getSourceLength() : null,
                    sameUrl ? kept.get().getSourceEtag() : null);
            if (read.isEmpty()) {
                repository.markUnchanged(kept.orElseThrow().getId(), clock.instant());
                return;
            }
            AudioWaveform waveform = kept.orElseGet(() -> new AudioWaveform(key.recitation(), key.surah()));
            waveform.record(url, read.get(), clock.instant());
            repository.save(waveform);
            log.info("waveform of recitation {} surah {}: {} s of sound in {} ms", key.recitation(), key.surah(),
                    read.get().durationMs() / 1000, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) {
            failed.put(key, clock.instant());
            log.warn("waveform of recitation {} surah {} not read: {}", key.recitation(), key.surah(), e.toString());
        } finally {
            waiting.remove(key);
        }
    }

    /**
     * Whether a surah failed a short while ago.
     *
     * @param key the surah
     * @return {@code true} to leave it alone
     */
    private boolean failedLately(SurahKey key) {
        Instant at = failed.get(key);
        if (at == null) {
            return false;
        }
        if (at.plus(properties.retryAfter()).isAfter(clock.instant())) {
            return true;
        }
        failed.remove(key, at);
        return false;
    }

    /**
     * Stops reading when the application stops.
     */
    @PreDestroy
    void stop() {
        worker.shutdownNow();
    }
}
