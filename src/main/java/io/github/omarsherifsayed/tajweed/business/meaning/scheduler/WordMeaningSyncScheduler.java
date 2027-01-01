package io.github.omarsherifsayed.tajweed.business.meaning.scheduler;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Looks once a day, on one instance only (ShedLock), whether QuranEnc's book of meanings must be asked for again; it is only when
 * its last good look is older than {@code tajweed.quranenc.recheck-after}. Off with the other syncs of QuranEnc.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.quranenc", name = "enabled", havingValue = "true")
public class WordMeaningSyncScheduler {

    /** Does the work. */
    private final WordMeaningSync sync;

    /**
     * The daily look.
     */
    @Scheduled(cron = "${tajweed.word-meanings.cron}", zone = "UTC")
    @SchedulerLock(name = "word-meanings-sync", lockAtLeastFor = "PT5M", lockAtMostFor = "PT2H")
    public void run() {
        sync.run(WordMeaningManifest.read().quranEnc());
    }
}
