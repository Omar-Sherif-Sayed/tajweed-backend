package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * An entry that answers the search.
 *
 * @param dictionary   the book's code
 * @param number       the entry's number in the book
 * @param head         its title
 * @param roots        its roots
 * @param rootInferred whether its root was worked out and is not written in the book
 * @param volume       the volume
 * @param page         the page, or {@code null} where the source does not give it
 * @param match        where the search was found
 * @param snippet      a part of its text, unchanged, around the first place found
 * @param marks        the places of the search in the snippet
 * @param cutBefore    whether text was left out before the snippet
 * @param cutAfter     whether text was left out after it
 */
@Schema(description = "An entry that answers the search, with a part of its text around the first place found.")
public record DtoDictionaryHit(String dictionary, int number, String head, List<String> roots, boolean rootInferred,
                               int volume, Integer page, Match match, String snippet, List<DtoTextRange> marks,
                               boolean cutBefore, boolean cutAfter) {

    /**
     * Where the search was found, in the order of the results.
     */
    @Schema(description = "ROOT: the entry's root; HEAD: its title; TEXT: the words one after another in its text; "
            + "WORDS: all the words, apart.")
    public enum Match {
        /** The entry's root. */
        ROOT,
        /** Its title. */
        HEAD,
        /** The words, one after another, in its text. */
        TEXT,
        /** All the words, apart, in its text. */
        WORDS
    }
}
