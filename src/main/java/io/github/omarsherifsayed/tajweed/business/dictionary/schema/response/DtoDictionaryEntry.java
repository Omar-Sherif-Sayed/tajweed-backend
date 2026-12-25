package io.github.omarsherifsayed.tajweed.business.dictionary.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One entry, whole.
 *
 * @param dictionary   its book
 * @param number       its number in the book
 * @param head         its title
 * @param roots        its roots
 * @param rootInferred whether its root was worked out and is not written in the book
 * @param section      whether it is a chapter's introduction and not a word
 * @param volume       the volume
 * @param page         the page, or {@code null} where the source does not give it
 * @param chapter      the chapter
 * @param text         its text, as the book has it
 * @param marks        the places of the search it was opened from, if any
 * @param previous     the entry before it in the book, or {@code null}
 * @param next         the entry after it, or {@code null}
 * @param sameRoot     the entries of its roots in every book, itself among them
 */
@Schema(description = "One entry of a book, whole, with its neighbours and the entries of the same root.")
public record DtoDictionaryEntry(DtoDictionary dictionary, int number, String head, List<String> roots,
                                 boolean rootInferred, boolean section, int volume, Integer page, String chapter,
                                 String text, List<DtoTextRange> marks, DtoDictionaryLink previous,
                                 DtoDictionaryLink next, List<DtoDictionaryLink> sameRoot) {
}
