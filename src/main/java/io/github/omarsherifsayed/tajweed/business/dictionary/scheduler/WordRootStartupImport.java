package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Reads the roots of the Quran's words once the application has started, on a background thread. On only when
 * {@code tajweed.word-roots.import-on-start} is {@code true} ({@code WORD_ROOTS_IMPORT_ON_START}); meant for one
 * instance, as it takes no ShedLock lock.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.word-roots", name = "import-on-start", havingValue = "true")
public class WordRootStartupImport {

    /** The import. */
    private final WordRootImport wordRootImport;

    /**
     * Starts the import in the background.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        Thread.ofVirtual().name("word-roots-import").start(() -> wordRootImport.run(WordRootManifest.read()));
        log.info("Word roots import started in the background (import-on-start)");
    }
}
