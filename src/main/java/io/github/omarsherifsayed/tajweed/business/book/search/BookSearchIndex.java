package io.github.omarsherifsayed.tajweed.business.book.search;

import io.github.omarsherifsayed.tajweed.business.book.repository.BookSearchRepository;
import io.github.omarsherifsayed.tajweed.business.book.repository.BookSearchRepository.Hit;
import io.github.omarsherifsayed.tajweed.business.text.search.SearchWords;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The texts of the books of adhkar, duas, ruqyah, virtues and the Names in memory, tidied for the search by the rules of every
 * book ({@link SearchWords}): «حصن المسلم», then each {@code book} (about 3 MB in all). A search stays in the books of
 * one kind. Read at the first search, and again when a book was added or corrected.
 */
@Component
@RequiredArgsConstructor
public class BookSearchIndex {

    /** A footnote's mark: its page and place are not words of the text. */
    private static final Pattern MARK = Pattern.compile("⟦[^⟧]*⟧");

    /** Reads the texts. */
    private final BookSearchRepository texts;

    /** What is searched now, or {@code null} before the first search. */
    private volatile Snapshot snapshot;

    /**
     * What a search found.
     *
     * @param hits   the texts of the page
     * @param total  how many were found in the book chosen, or in all
     * @param counts book → how many were found in it, whatever book was chosen
     */
    public record Found(List<Hit> hits, int total, Map<String, Integer> counts) {
    }

    /**
     * A text as it is searched.
     *
     * @param kind  its book's kind
     * @param hit   whose it is
     * @param plain its words, tidied
     */
    private record Entry(String kind, Hit hit, String plain) {
    }

    /**
     * One reading of the database.
     *
     * @param books   the books it holds, with their checksums
     * @param entries the texts
     */
    private record Snapshot(String books, List<Entry> entries) {
    }

    /**
     * Searches the texts.
     *
     * @param query words, with or without tashkeel
     * @param kind  the kind of the books searched in, or {@code null} for every book
     * @param book  the code of the book searched in, or {@code null} for all of them
     * @param page  the page, from 0
     * @param size  the page's size
     * @return what was found
     */
    public Found search(String query, String kind, String book, int page, int size) {
        List<String> words = SearchWords.words(query);
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (words.isEmpty()) {
            return new Found(List.of(), 0, counts);
        }
        List<Hit> together = new ArrayList<>();
        List<Hit> others = new ArrayList<>();
        for (Entry e : current().entries()) {
            int match = kind == null || kind.equals(e.kind()) ? SearchWords.match(e.plain(), words) : SearchWords.NONE;
            if (match != SearchWords.NONE) {
                counts.merge(e.hit().book(), 1, Integer::sum);
                if (book == null || book.equals(e.hit().book())) {
                    (match == SearchWords.TOGETHER ? together : others).add(e.hit());
                }
            }
        }
        together.addAll(others);
        return new Found(together.stream().skip((long) page * size).limit(size).toList(), together.size(), counts);
    }

    /**
     * What is searched now: read again when the books are not those it was read from.
     *
     * @return the texts
     */
    private Snapshot current() {
        String books = texts.books();
        Snapshot now = snapshot;
        if (now == null || !now.books().equals(books)) {
            now = new Snapshot(books, texts.texts(t -> new Entry(t.kind(), t.hit(),
                    SearchWords.plain(MARK.matcher(t.text()).replaceAll(" ")))));
            snapshot = now;
        }
        return now;
    }
}
