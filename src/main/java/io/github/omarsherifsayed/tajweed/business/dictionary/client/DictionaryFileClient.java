package io.github.omarsherifsayed.tajweed.business.dictionary.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * The files of «خزانة المعاجم» (khizanat-almaajim) at one fixed commit of its repository. A file is returned as bytes,
 * so that its checksum is taken before anything reads it.
 */
@HttpExchange
public interface DictionaryFileClient {

    /**
     * One file of entries.
     *
     * @param commit     the commit the list of books was made from
     * @param dictionary the book's folder, e.g. {@code lisan}
     * @param file       the file's name, e.g. {@code 01.json}
     * @return the file, unchanged: a JSON array of entries
     */
    @GetExchange("/{commit}/data/{dictionary}/{file}")
    byte[] file(@PathVariable("commit") String commit, @PathVariable("dictionary") String dictionary,
                @PathVariable("file") String file);
}
