package io.github.omarsherifsayed.tajweed.business.translation.scheduler;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs the translation sync on the Quran Foundation's schedule, when it is due, on one instance at a time. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.quran-foundation", name = "enabled", havingValue = "true")
public class TranslationSyncScheduler {

    /** The sync. */
    private final TranslationSync sync;

    /** Runs the sync when it is due. */
    @Scheduled(cron = "${tajweed.quran-foundation.cron}", zone = "UTC")
    @SchedulerLock(name = "translation-sync", lockAtLeastFor = "PT5M", lockAtMostFor = "PT6H")
    public void run() {
        if (sync.isDue()) {
            sync.run();
        }
    }
}
