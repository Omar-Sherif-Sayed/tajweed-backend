package io.github.omarsherifsayed.tajweed.business.hadith.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.repository.HadithEditionRepository;
import io.github.omarsherifsayed.tajweed.business.hadith.repository.Keyed;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadith;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithText;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapterText;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollection;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithPlace;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.text.BookPassage;
import io.github.omarsherifsayed.tajweed.business.text.BookTexts;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Reads the books of hadith that are not sunnah.com's (the tables of V1_10_0) in the shape of the collections, so that they are
 * browsed and searched beside them. Nothing of the books is changed.
 */
@Component
@RequiredArgsConstructor
class HadithBookReader {

    /** Whose text it is. */
    static final DtoCredit OPENITI = new DtoCredit("OpenITI", "https://doi.org/10.5281/zenodo.17767721",
            "OpenITI corpus 2025.1.9, CC BY-NC-SA 4.0");

    /** Reads the books. */
    private final HadithEditionRepository editions;

    /** Joins a text with its Quran passages. */
    private final BookTexts texts;

    /**
     * The books, in their order.
     *
     * @return the books
     */
    List<Keyed<DtoHadithCollection>> collections() {
        return editions.collections();
    }

    /**
     * A book.
     *
     * @param name its name in the paths
     * @return it, or empty when there is none
     */
    Optional<Keyed<DtoHadithCollection>> find(String name) {
        return collections().stream().filter(c -> c.value().name().equals(name)).findFirst();
    }

    /**
     * The sections of a book, in its order; the introduction's number is 0.
     *
     * @param book the book's key
     * @return the sections
     */
    List<Keyed<DtoHadithBook>> sections(int book) {
        return editions.sections(book);
    }

    /**
     * One page of a section's texts.
     *
     * @param section the section's key
     * @param page    the page, from 0
     * @param size    the page's size
     * @return their keys, in the book's order
     */
    List<Integer> items(int section, int page, int size) {
        return editions.items(section, page, size);
    }

    /**
     * A chapter whole.
     *
     * @param id its key
     * @return the chapter, or empty when there is none
     */
    Optional<DtoHadithChapter> chapter(int id) {
        return editions.chapter(id).map(c -> {
            List<Integer> items = editions.itemsOfChapter(id);
            Map<Integer, DtoCollectionHadith> whole = hadiths(items);
            DtoHadithCollection book = collections().stream().filter(b -> b.id() == c.book()).findFirst().orElseThrow().value();
            DtoHadithBook section = sections(c.book()).stream().filter(b -> b.id() == c.section()).findFirst().orElseThrow().value();
            return new DtoHadithChapter(new DtoHadithPlace(book.name(), book.titleAr(), book.titleEn(), section),
                    List.of(new DtoHadithChapterText("ar", null, c.title(), null)), items.stream().map(whole::get).toList());
        });
    }

    /**
     * Some texts, whole, each with its chapter's title and its Quran passages from the Tanzil text.
     *
     * @param ids their keys
     * @return key → text
     */
    Map<Integer, DtoCollectionHadith> hadiths(List<Integer> ids) {
        Map<Integer, DtoCollectionHadith> whole = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            return whole;
        }
        List<BookPassage> passages = editions.passages(ids);
        for (HadithEditionRepository.Item i : editions.texts(ids)) {
            whole.put(i.id(), new DtoCollectionHadith(i.number(), i.chapter(),
                    List.of(new DtoCollectionHadithText("ar", null, i.chapterTitle(), i.text(), List.of(), null,
                            texts.text(i.text(), List.of(), BookTexts.own(passages, null, i.id()), 0).quran())),
                    i.sourceUrl(), i.page(), null));
        }
        return whole;
    }
}
