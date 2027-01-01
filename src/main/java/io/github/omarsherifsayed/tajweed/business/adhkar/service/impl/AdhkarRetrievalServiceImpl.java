package io.github.omarsherifsayed.tajweed.business.adhkar.service.impl;

import io.github.omarsherifsayed.tajweed.business.adhkar.repository.HisnRepository;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapter;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapters;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarSource;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarVirtue;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarVirtues;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoDhikr;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoDhikrSunnah;
import io.github.omarsherifsayed.tajweed.business.adhkar.service.AdhkarRetrievalService;
import io.github.omarsherifsayed.tajweed.business.book.HisnBook;
import io.github.omarsherifsayed.tajweed.business.text.BookFootnote;
import io.github.omarsherifsayed.tajweed.business.text.BookPassage;
import io.github.omarsherifsayed.tajweed.business.text.BookTables;
import io.github.omarsherifsayed.tajweed.business.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.text.repository.BookPartRepository;
import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoBookText;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the answers of «حصن المسلم». Nothing of the book is changed: its texts are given as stored, the footnote marks and the
 * ﴿ ﴾ left in place; a Quran passage's words are cut from the Tanzil text of the {@code ayah} table by the word
 * numbers the import checked. Each text says whether it holds words of the Quran outside ﴿ ﴾ ({@link BookTexts}),
 * so that a client never hides their tashkeel.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdhkarRetrievalServiceImpl implements AdhkarRetrievalService {

    /** The book and its two sources (the author, 2026-12-07). */
    static final DtoAdhkarSource SOURCE = new DtoAdhkarSource(HisnBook.TITLE, HisnBook.AUTHOR,
            "https://binwahaf.com/ar/book/854/", "https://sunnah.com/hisn",
            "The book's notice: free to print and distribute, without deletion, addition or change — وقف لله تعالى");

    /** The last part of the book. */
    private static final int LAST_CHAPTER = 132;

    /** The first part (the preface). */
    private static final int FIRST_CHAPTER = -1;

    /** The part «فضل الذكر». */
    private static final int FADL_AL_DHIKR = 0;

    /** A footnote mark. */
    private static final Pattern MARK = Pattern.compile("⟦(\\d+):(\\d+)⟧");

    /** Reads the book. */
    private final HisnRepository hisn;

    /** Reads the footnotes and the Quran passages. */
    private final BookPartRepository parts;

    /** Joins a text with its footnotes and Quran passages. */
    private final BookTexts texts;

    /**
     * {@inheritDoc}
     *
     * @return the parts
     */
    @Override
    public DtoAdhkarChapters getChapters() {
        return new DtoAdhkarChapters(hisn.chapterSummaries(), SOURCE);
    }

    /**
     * {@inheritDoc}
     *
     * @param number the part's number
     * @return the part
     */
    @Override
    public DtoAdhkarChapter getChapter(int number) {
        HisnRepository.Chapter c = hisn.chapter(number)
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_ADHKAR_CHAPTER));
        List<HisnRepository.Item> items = hisn.items(number);
        List<BookFootnote> footnotes = parts.footnotesOfChapter(BookTables.HISN, number);
        List<BookPassage> passages = parts.passagesOfChapter(BookTables.HISN, number);
        Map<String, DtoDhikrSunnah> sunnah = hisn.sunnah(
                items.stream().map(HisnRepository.Item::sunnahNumber).filter(Objects::nonNull).toList());
        List<DtoDhikr> dhikrs = items.stream().map(i -> dhikr(i, footnotes, passages, sunnah)).toList();
        DtoBookText introText = c.text() == null ? null
                : texts.text(c.text(), BookTexts.own(footnotes, number, null), BookTexts.own(passages, number, null), 0);
        return new DtoAdhkarChapter(number, c.title(), c.page(), introText, dhikrs,
                number > FIRST_CHAPTER ? number - 1 : null, number < LAST_CHAPTER ? number + 1 : null, SOURCE);
    }

    /**
     * {@inheritDoc}
     *
     * @return the virtues
     */
    @Override
    public DtoAdhkarVirtues getVirtues() {
        List<BookFootnote> footnotes = parts.footnotes(BookTables.HISN);
        List<BookPassage> passages = parts.passages(BookTables.HISN);
        Map<Integer, HisnRepository.Item> items = hisn.items();
        Map<Integer, HisnRepository.Chapter> chapters = new HashMap<>();
        hisn.chapters().forEach(c -> chapters.put(c.number(), c));
        HisnRepository.Chapter fadl = chapters.get(FADL_AL_DHIKR);
        Map<Integer, BookFootnote> byId = new HashMap<>();
        footnotes.forEach(f -> byId.put(f.id(), f));
        List<DtoAdhkarVirtue> list = new ArrayList<>();
        for (HisnRepository.Virtue v : hisn.virtues()) {
            BookFootnote f = v.footnote() == null ? null : byId.get(v.footnote());
            if ("FADL_AL_DHIKR".equals(v.kind())) {
                list.add(new DtoAdhkarVirtue(v.position(), v.kind(), FADL_AL_DHIKR, fadl.title(), null,
                        piece(fadl.text(), f, BookTexts.own(footnotes, FADL_AL_DHIKR, null),
                                BookTexts.own(passages, FADL_AL_DHIKR, null))));
                continue;
            }
            HisnRepository.Item i = items.get(f == null ? v.item() : f.item());
            DtoBookText text = f != null ? new DtoBookText(f.text(), List.of(), List.of(), texts.holdsQuranWording(f.text()))
                    : texts.text(i.text(), BookTexts.own(footnotes, null, i.id()), BookTexts.own(passages, null, i.id()), 0);
            list.add(new DtoAdhkarVirtue(v.position(), v.kind(), i.chapter(), chapters.get(i.chapter()).title(), i.id(), text));
        }
        return new DtoAdhkarVirtues(list, SOURCE);
    }

    /**
     * A dhikr's answer.
     *
     * @param row       its row
     * @param footnotes the footnotes of its part
     * @param passages  the passages of its part
     * @param sunnah    sunnah.com's entries by number
     * @return the dhikr
     */
    private DtoDhikr dhikr(HisnRepository.Item row, List<BookFootnote> footnotes, List<BookPassage> passages,
            Map<String, DtoDhikrSunnah> sunnah) {
        String number = row.sunnahNumber();
        DtoDhikrSunnah onSunnah = number == null ? null
                : sunnah.getOrDefault(number, new DtoDhikrSunnah(number, "https://sunnah.com/hisn:" + number, null));
        return new DtoDhikr(row.id(), row.number(), row.page(), texts.text(row.text(),
                BookTexts.own(footnotes, null, row.id()), BookTexts.own(passages, null, row.id()), 0),
                row.repeatCount(), row.repeatText(), onSunnah);
    }

    /**
     * The piece of «فضل الذكر» that ends at a footnote's mark: from after the mark before it.
     *
     * @param text      the text of «فضل الذكر»
     * @param footnote  the footnote that closes the piece
     * @param footnotes the part's footnotes
     * @param passages  the part's passages
     * @return the piece with its footnote and passages
     */
    private DtoBookText piece(String text, BookFootnote footnote, List<BookFootnote> footnotes,
            List<BookPassage> passages) {
        String mark = "⟦" + footnote.page() + ":" + footnote.marker() + "⟧";
        int end = text.indexOf(mark) + mark.length();
        int start = 0;
        Matcher m = MARK.matcher(text);
        while (m.find() && m.end() < end) {
            start = m.end();
        }
        int skipped = (int) text.substring(0, start).chars().filter(ch -> ch == '﴿').count();
        String piece = text.substring(start, end).replaceFirst("^[\\s،.]+", "");
        return texts.text(piece, footnotes, passages, skipped);
    }
}
