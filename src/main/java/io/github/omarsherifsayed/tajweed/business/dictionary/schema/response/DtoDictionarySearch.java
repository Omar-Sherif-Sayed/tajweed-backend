package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The answer to a search.
 *
 * @param total   the results in the chosen books
 * @param page    the page given, from 0
 * @param size    results a page
 * @param counts  the results of every book, chosen or not, in the order of the books
 * @param results the page's results
 */
@Schema(description = "The entries that answer the search: by root, then by title, then inside the text, "
        + "where the entries of the root the word may come from are first.")
public record DtoDictionarySearch(int total, int page, int size, List<DtoDictionaryCount> counts,
                                  List<DtoDictionaryHit> results) {
}
