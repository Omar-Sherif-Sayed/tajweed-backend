package io.github.omarsherifsayed.tajweed.business.book.service.impl;

import io.github.omarsherifsayed.tajweed.business.book.HisnBook;
import io.github.omarsherifsayed.tajweed.business.book.repository.BookRepository;
import io.github.omarsherifsayed.tajweed.business.book.repository.BookSearchRepository;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBook;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookChapter;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookChapterSummary;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookItem;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSearch;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSearchCount;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBookSearchHit;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoBooks;
import io.github.omarsherifsayed.tajweed.business.book.schema.response.DtoNameOfAllah;
import io.github.omarsherifsayed.tajweed.business.book.search.BookSearchIndex;
import io.github.omarsherifsayed.tajweed.business.book.service.BookRetrievalService;
import io.github.omarsherifsayed.tajweed.business.text.BookFootnote;
import io.github.omarsherifsayed.tajweed.business.text.BookPassage;
import io.github.omarsherifsayed.tajweed.business.text.BookTables;
import io.github.omarsherifsayed.tajweed.business.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.text.repository.BookPartRepository;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the answers of the books. Nothing of the books is changed: their texts are given as stored; only the sign that says
 * «this is a heading» is taken off and told by {@link DtoBookItem#heading()}.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookRetrievalServiceImpl implements BookRetrievalService {

    /** What a heading's stored text starts with. */
    private static final String HEADING = "§ ";

    /** Reads the books. */
    private final BookRepository books;

    /** Reads the footnotes and the Quran passages. */
    private final BookPartRepository parts;

    /** Joins a text with its footnotes and Quran passages. */
    private final BookTexts texts;

    /** Searches the texts of the books. */
    private final BookSearchIndex index;

    /** Reads the texts found. */
    private final BookSearchRepository found;

    /**
     * {@inheritDoc}
     *
     * @param kind the kind of the books, or {@code null} for every book
     * @return the books
     */
    @Override
    public DtoBooks getBooks(String kind) {
        Map<Integer, List<DtoBookChapterSummary>> chapters = books.chapters(kind);
        Map<Integer, List<DtoNameOfAllah>> names = books.names(kind);
        return new DtoBooks(books.books(kind).entrySet().stream().map(b -> new DtoBook(b.getValue(),
                chapters.getOrDefault(b.getKey(), List.of()), names.getOrDefault(b.getKey(), List.of()))).toList());
    }

    /**
     * {@inheritDoc}
     *
     * @param code   the book's code
     * @param number the chapter's place in the book
     * @return the chapter
     */
    @Override
    public DtoBookChapter getChapter(String code, int number) {
        BookRepository.Chapter c = books.chapter(code, number)
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_BOOK_CHAPTER));
        List<BookFootnote> footnotes = parts.footnotesOfChapter(BookTables.BOOK, c.id());
        List<BookPassage> passages = parts.passagesOfChapter(BookTables.BOOK, c.id());
        List<DtoBookItem> items = books.items(c.id()).stream().map(i -> {
            boolean heading = i.text().startsWith(HEADING);
            return new DtoBookItem(i.position(), i.number(), heading, i.page(),
                    texts.text(heading ? i.text().substring(HEADING.length()) : i.text(),
                            BookTexts.own(footnotes, null, i.id()), BookTexts.own(passages, null, i.id()), 0),
                    i.repeatCount(), i.repeatText());
        }).toList();
        return new DtoBookChapter(number, c.title(), c.part(), c.page(), c.text() == null ? null : texts.text(c.text(),
                BookTexts.own(footnotes, c.id(), null), BookTexts.own(passages, c.id(), null), 0), items,
                number > 1 ? number - 1 : null, number < c.last() ? number + 1 : null, books.book(code));
    }

    /**
     * {@inheritDoc}
     *
     * @param query words, with or without tashkeel
     * @param kind  the kind of the books, or {@code null} for every book
     * @param book  the code of the book searched in, or {@code null} for all
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the page
     */
    @Override
    public DtoBookSearch search(String query, String kind, String book, int page, int size) {
        BookSearchIndex.Found result = index.search(query, kind, book, page, size);
        List<DtoBookSearchCount> counts = new ArrayList<>();
        result.counts().forEach((code, count) -> counts.add(HisnBook.CODE.equals(code)
                ? new DtoBookSearchCount(code, HisnBook.TITLE, HisnBook.AUTHOR, count)
                : books.searchCount(code, count)));
        return new DtoBookSearch(result.hits().stream().map(this::hit).toList(), page, size, result.total(), counts);
    }

    /**
     * A text found, with its footnotes and Quran passages.
     *
     * @param h whose it is
     * @return the text
     */
    private DtoBookSearchHit hit(BookSearchRepository.Hit h) {
        BookTables tables = HisnBook.CODE.equals(h.book()) ? BookTables.HISN : BookTables.BOOK;
        return new DtoBookSearchHit(h.book(), h.chapter(), h.title(), h.number(), h.page(), texts.text(found.text(h),
                parts.footnotesOfText(tables, h.own(), h.id()), parts.passagesOfText(tables, h.own(), h.id()), 0));
    }
}
