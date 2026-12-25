package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Reads the dictionary's books once the application has started, on a background thread. On only when
 * {@code tajweed.dictionary.import-on-start} is {@code true} ({@code DICTIONARY_IMPORT_ON_START}); meant for one
 * instance, as it takes no ShedLock lock.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tajweed.dictionary", name = "import-on-start", havingValue = "true")
public class DictionaryStartupImport {

    /** The import. */
    private final DictionaryImport dictionaryImport;

    /**
     * Starts the import in the background.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        Thread.ofVirtual().name("dictionary-import").start(
                () -> dictionaryImport.run(DictionaryManifest.read()));
        log.info("Dictionary import started in the background (import-on-start)");
    }
}
