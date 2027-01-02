package io.github.omarsherifsayed.tajweed.business.reciter.scheduler;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Looks once a day whether the times of the words are due, and syncs them on one instance only (ShedLock): the Quran Foundation asks for a sync at
 * least every 7 days. Off when {@code tajweed.quran-foundation.enabled} is {@code false}.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.quran-foundation", name = "enabled", havingValue = "true")
public class WordTimingSyncScheduler {

    /** Does the work. */
    private final WordTimingSync sync;

    /**
     * The daily look.
     */
    @Scheduled(cron = "${tajweed.quran-foundation.cron}", zone = "UTC")
    @SchedulerLock(name = "qf-word-timings", lockAtLeastFor = "PT5M", lockAtMostFor = "PT6H")
    public void run() {
        if (sync.isDue()) {
            sync.run();
        }
    }
}
