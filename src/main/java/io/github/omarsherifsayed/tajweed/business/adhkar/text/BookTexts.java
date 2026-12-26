package io.github.omarsherifsayed.tajweed.business.adhkar.text;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarAyah;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarFootnote;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarQuran;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarText;
import io.github.omarsherifsayed.tajweed.business.quran.search.QuranWording;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Joins a stored text of a book with its footnotes and its Quran passages. Nothing of the book is changed: the footnote
 * marks and the ﴿ ﴾ stay in place; a passage's words are cut from the Tanzil text of the {@code ayah} table by the word
 * numbers the import checked. Each text says whether it holds words of the Quran outside ﴿ ﴾ ({@link QuranWording}), so
 * that a client never hides their tashkeel.
 */
@Component
@RequiredArgsConstructor
public class BookTexts {

    /** A footnote mark. */
    private static final Pattern MARK = Pattern.compile("⟦(\\d+):(\\d+)⟧");

    /** A letter: a piece of an ayah holding one is a word; a pause mark or ۞ alone is not. */
    private static final Pattern LETTER = Pattern.compile("[\\u0621-\\u064A\\u0671]");

    /** The database. */
    private final JdbcTemplate jdbc;

    /** The runs of Quran words, built on first use from the search text (content that changes only by migration). */
    private volatile QuranWording wording;

    /**
     * A text with its footnotes, in the order of their marks, and its passages.
     *
     * @param text      the text
     * @param footnotes its owner's footnotes
     * @param passages  its owner's passages
     * @param skipped   how many ﴿ ﴾ of the owner come before this text (for a piece of a text)
     * @return the answer
     */
    public DtoAdhkarText text(String text, List<BookFootnote> footnotes, List<BookPassage> passages, int skipped) {
        Map<String, BookFootnote> byMark = new HashMap<>();
        footnotes.forEach(f -> byMark.put(f.page() + ":" + f.marker(), f));
        List<DtoAdhkarFootnote> notes = new ArrayList<>();
        Matcher m = MARK.matcher(text);
        while (m.find()) {
            BookFootnote f = byMark.get(m.group(1) + ":" + m.group(2));
            if (f != null) {
                notes.add(new DtoAdhkarFootnote(m.group(1) + ":" + m.group(2), f.text()));
            }
        }
        int count = (int) text.chars().filter(ch -> ch == '﴿').count();
        List<DtoAdhkarQuran> quran = new ArrayList<>();
        for (BookPassage p : passages.stream().sorted(Comparator.comparingInt(BookPassage::occurrence)).toList()) {
            if (p.occurrence() > skipped && p.occurrence() <= skipped + count) {
                quran.add(new DtoAdhkarQuran(p.occurrence() - skipped, p.surah(), p.surahName(), p.ayahFrom(),
                        p.ayahTo(), ayahs(p)));
            }
        }
        QuranWording w = wording();
        boolean quranWording = w.holds(text) || notes.stream().anyMatch(n -> w.holds(n.text()));
        return new DtoAdhkarText(text, notes, quran, quranWording);
    }

    /**
     * The runs of Quran words, read once from {@code ayah_search_text} («Simple (Clean)», 6,236 ayahs).
     *
     * @return the runs
     */
    private QuranWording wording() {
        QuranWording w = wording;
        if (w == null) {
            w = new QuranWording(jdbc.queryForList(
                    "select text_simple_clean from ayah_search_text order by ayah_id", String.class));
            wording = w;
        }
        return w;
    }

    /**
     * Whether a text holds words of the Quran outside ﴿ ﴾.
     *
     * @param text the text
     * @return {@code true} when four words or more in a row are of one ayah
     */
    public boolean holdsQuranWording(String text) {
        return wording().holds(text);
    }

    /**
     * The ayahs of a passage from the Tanzil text, cut to the quoted words.
     *
     * @param p the passage
     * @return its ayahs
     */
    private List<DtoAdhkarAyah> ayahs(BookPassage p) {
        return jdbc.query("select number_in_surah, text_uthmani from ayah where surah_id = ? "
                + "and number_in_surah between ? and ? order by number_in_surah", (rs, n) -> {
                    int a = rs.getInt(1);
                    Integer from = a == p.ayahFrom() ? p.wordFrom() : null;
                    Integer to = a == p.ayahTo() ? p.wordTo() : null;
                    return new DtoAdhkarAyah(a, words(rs.getString(2), from, to), from == null, to == null);
                }, p.surah(), p.ayahFrom(), p.ayahTo());
    }

    /**
     * The words {@code from} … {@code to} of an ayah, counting only the pieces that hold a letter; a pause mark between
     * them is kept, one before the first or after the last is not.
     *
     * @param ayah the ayah's text
     * @param from the first word, or {@code null} for the start
     * @param to   the last word, or {@code null} for the end
     * @return the words, joined as in the text
     */
    public static String words(String ayah, Integer from, Integer to) {
        if (from == null && to == null) {
            return ayah;
        }
        String[] pieces = ayah.split(" ");
        int first = 0;
        int last = pieces.length - 1;
        int word = 0;
        for (int k = 0; k < pieces.length; k++) {
            if (LETTER.matcher(pieces[k]).find()) {
                word++;
                if (from != null && word == from) {
                    first = k;
                }
                if (to != null && word == to) {
                    last = k;
                }
            }
        }
        return String.join(" ", Arrays.copyOfRange(pieces, first, last + 1));
    }

    /**
     * The footnotes or passages of one owner.
     *
     * @param all     the rows
     * @param chapter the part, when the owner is a part's own text
     * @param item    the dhikr, when the owner is a dhikr
     * @param <T>     the row's type
     * @return the owner's rows
     */
    public static <T extends BookOwned> List<T> own(List<T> all, Integer chapter, Integer item) {
        return all.stream().filter(r -> item != null ? item.equals(r.item())
                : r.item() == null && chapter.equals(r.chapter())).toList();
    }
}
