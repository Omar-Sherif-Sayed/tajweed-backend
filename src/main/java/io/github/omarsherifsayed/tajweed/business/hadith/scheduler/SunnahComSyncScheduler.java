package io.github.omarsherifsayed.tajweed.business.hadith.scheduler;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Looks every hour whether the sunnah.com sync is due (never finished, paused at the day's limit, or a book older than
 * 25 days) and runs it, on one instance only (ShedLock). The first fill is about 2,000 requests, under one day's
 * limit. Off when {@code tajweed.sunnah-com.enabled} is {@code false}; does nothing without a key.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.sunnah-com", name = "enabled", havingValue = "true")
public class SunnahComSyncScheduler {

    /** Does the work. */
    private final SunnahComSync sync;

    /** Joins the commentaries to the hadiths that came. */
    private final HadithCommentaryImport commentaries;

    /**
     * The hourly look.
     */
    @Scheduled(cron = "${tajweed.sunnah-com.cron}", zone = "UTC")
    @SchedulerLock(name = "sunnah-com-sync", lockAtLeastFor = "PT5M", lockAtMostFor = "PT6H")
    public void run() {
        if (sync.isDue()) {
            sync.run();
            commentaries.read();
        }
    }
}
