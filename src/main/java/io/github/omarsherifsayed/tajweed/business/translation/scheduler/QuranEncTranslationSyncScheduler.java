package io.github.omarsherifsayed.tajweed.business.translation.scheduler;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the QuranEnc translation sync once a day, on one instance only (ShedLock): one request for the versions, and a
 * whole translation fetched only when it is new or changed. Off when {@code tajweed.quranenc.enabled} is {@code false}.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.quranenc", name = "enabled", havingValue = "true")
public class QuranEncTranslationSyncScheduler {

    /** Does the work. */
    private final QuranEncTranslationSync sync;

    /**
     * The daily look.
     */
    @Scheduled(cron = "${tajweed.quranenc.cron}", zone = "UTC")
    @SchedulerLock(name = "quranenc-translation-sync", lockAtLeastFor = "PT5M", lockAtMostFor = "PT12H")
    public void run() {
        sync.run();
    }
}
