package io.github.omarsherifsayed.tajweed.business.meaning.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Fills the meanings of the ayahs' words once the application has started, on a background thread: the entries' ayahs, then
 * QuranEnc's book. On only when {@code tajweed.word-meanings.load-on-start} is {@code true} ({@code WORD_MEANINGS_LOAD_ON_START});
 * meant for one instance, as it takes no ShedLock lock, and to be switched on after the dictionary is read.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.word-meanings", name = "load-on-start", havingValue = "true")
public class WordMeaningStartup {

    /** Finds the entries' ayahs. */
    private final EntryAyahImport entryAyahImport;

    /** Reads QuranEnc's book. */
    private final WordMeaningSync wordMeaningSync;

    /**
     * Starts both in the background.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        WordMeaningManifest manifest = WordMeaningManifest.read();
        Thread.ofVirtual().name("word-meanings-load").start(() -> {
            entryAyahImport.run(manifest.entries());
            wordMeaningSync.run(manifest.quranEnc());
        });
        log.info("Word meanings are being read in the background (load-on-start)");
    }
}
