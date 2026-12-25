package io.github.omarsherifsayed.tajweed.business.dictionary.client;

import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * The file of the Quranic Arabic Corpus, at the address of {@code tajweed.word-roots.url}. It is returned as bytes, so
 * that its checksum is taken before anything reads it.
 */
@HttpExchange
public interface WordRootFileClient {

    /**
     * The whole file.
     *
     * @return the file, unchanged
     */
    @GetExchange
    byte[] file();
}
