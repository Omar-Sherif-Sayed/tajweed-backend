package io.github.omarsherifsayed.tajweed.business.adhkar.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A text of the book with what it refers to: its footnote marks are written {@code ⟦page:marker⟧} and its Quran
 * passages between ﴿ ﴾; a client shows each mark as a link to its footnote and puts the n-th passage of
 * {@code quran} in place of the n-th ﴿ ﴾.
 *
 * @param text         the text as printed
 * @param footnotes    its footnotes, in the order of their marks
 * @param quran        its Quran passages, in order
 * @param quranWording whether the text or one of its footnotes holds words of the Quran outside ﴿ ﴾ — four words or
 *                     more in a row of one ayah ({@code QuranWording}); a client then never hides its tashkeel (the
 *                     author, 2026-12-09: when unsure, keep the tashkeel)
 */
@Schema(description = "A text of the book with its footnotes and Quran passages.")
public record DtoAdhkarText(String text, List<DtoAdhkarFootnote> footnotes, List<DtoAdhkarQuran> quran,
        boolean quranWording) {
}
