package io.github.omarsherifsayed.tajweed.business.translation.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Runs the QuranEnc translation sync once the application has started, on a background thread — for a new database,
 * and by hand before every release of the app (IslamHouse's condition of 2026-12-15: the copy refreshed from their API
 * at every release). On only when {@code tajweed.quranenc.sync-on-start} is {@code true} ({@code QURANENC_SYNC_ON_START});
 * meant for one instance, as it takes no ShedLock lock.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.quranenc", name = "sync-on-start", havingValue = "true")
public class QuranEncStartupSync {

    /** The sync. */
    private final QuranEncTranslationSync sync;

    /**
     * Starts the sync in the background.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        Thread.ofVirtual().name("quranenc-startup-sync").start(sync::run);
        log.info("QuranEnc translation sync started in the background (sync-on-start)");
    }
}
