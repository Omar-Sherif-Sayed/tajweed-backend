package io.github.omarsherifsayed.tajweed.business.cause.service.impl;

import io.github.omarsherifsayed.tajweed.business.book.repository.BookRepository;
import io.github.omarsherifsayed.tajweed.business.cause.RevelationCauses;
import io.github.omarsherifsayed.tajweed.business.cause.schema.response.DtoAyahCauses;
import io.github.omarsherifsayed.tajweed.business.cause.schema.response.DtoCauseBook;
import io.github.omarsherifsayed.tajweed.business.cause.service.AyahCauseRetrievalService;
import io.github.omarsherifsayed.tajweed.business.quran.repository.AyahRepository;
import io.github.omarsherifsayed.tajweed.business.text.BookFootnote;
import io.github.omarsherifsayed.tajweed.business.text.BookPassage;
import io.github.omarsherifsayed.tajweed.business.text.BookTables;
import io.github.omarsherifsayed.tajweed.business.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.text.repository.BookPartRepository;
import io.github.omarsherifsayed.tajweed.business.text.schema.response.DtoBookText;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gives the texts that {@link RevelationCauses} places at an ayah, as stored. A book that is not in the database, or is there in
 * another state than the one its places were taken from, is left out: a text is never shown at an ayah it does not speak of.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AyahCauseRetrievalServiceImpl implements AyahCauseRetrievalService {

    /** Which texts are about which ayah. */
    private final RevelationCauses causes;

    /** Reads the ayahs. */
    private final AyahRepository ayahs;

    /** Reads the books. */
    private final BookRepository books;

    /** Reads the footnotes and the Quran passages. */
    private final BookPartRepository parts;

    /** Joins a text with its footnotes and Quran passages. */
    private final BookTexts texts;

    /**
     * {@inheritDoc}
     *
     * @param surah the surah
     * @param ayah  the ayah
     * @return the books that speak of it
     */
    @Override
    public DtoAyahCauses getAyahCauses(int surah, int ayah) {
        if (ayahs.findBySurahIdAndNumberInSurah((short) surah, (short) ayah).isEmpty()) {
            throw new BaseException(ErrorCode.NOT_FOUND_AYAH);
        }
        List<DtoCauseBook> found = new ArrayList<>();
        for (RevelationCauses.Book book : causes.books()) {
            RevelationCauses.Place place = book.place(surah, ayah);
            if (place != null && books.holds(book.code(), book.sha256())) {
                books.chapter(book.code(), place.chapter()).ifPresent(c -> found.add(new DtoCauseBook(books.book(book.code()),
                        place.chapter(), c.title(), texts(c.id(), place.items()))));
            }
        }
        return new DtoAyahCauses(found);
    }

    /**
     * Some texts of a chapter.
     *
     * @param chapter the chapter's key
     * @param items   their places in it
     * @return the texts, each with its footnotes and Quran passages
     */
    private List<DtoBookText> texts(int chapter, List<Integer> items) {
        List<BookFootnote> footnotes = parts.footnotesOfChapter(BookTables.BOOK, chapter);
        List<BookPassage> passages = parts.passagesOfChapter(BookTables.BOOK, chapter);
        return books.items(chapter).stream().filter(i -> items.contains(i.position())).map(i -> texts.text(i.text(),
                BookTexts.own(footnotes, null, i.id()), BookTexts.own(passages, null, i.id()), 0)).toList();
    }
}
