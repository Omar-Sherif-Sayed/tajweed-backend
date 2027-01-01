package io.github.omarsherifsayed.tajweed.business.hadith.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.repository.Keyed;
import io.github.omarsherifsayed.tajweed.business.hadith.repository.SunnahRepository;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadith;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithPage;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithText;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBooks;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollection;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollections;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanation;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanations;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithGrade;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithNameList;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithNameLists;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithPlace;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithSearch;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithSearchCount;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithSearchHit;
import io.github.omarsherifsayed.tajweed.business.hadith.search.HadithNames;
import io.github.omarsherifsayed.tajweed.business.hadith.search.HadithSearchIndex;
import io.github.omarsherifsayed.tajweed.business.hadith.service.HadithCollectionRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads sunnah.com's collections, books and hadiths as {@code SunnahComSync} stored them — the texts and grades exactly
 * as received.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HadithCollectionRetrievalServiceImpl implements HadithCollectionRetrievalService {

    /** Reads sunnah.com's collections. */
    private final SunnahRepository sunnah;

    /** Finds the hadiths of a search. */
    private final HadithSearchIndex index;

    /** The books that are not sunnah.com's. */
    private final HadithBookReader own;

    /** What the books say of a hadith. */
    private final HadithExplanationReader explanations;

    /**
     * {@inheritDoc}
     *
     * @return the collections
     */
    @Override
    public DtoHadithCollections getCollections() {
        List<DtoHadithCollection> list = new ArrayList<>();
        sunnah.collections().stream().map(Keyed::value).filter(c -> c.hadithCount() > 0).forEach(list::add);
        own.collections().forEach(c -> list.add(c.value()));
        return new DtoHadithCollections(list, explanations.commentaries(), HadithMapper.SUNNAH_COM);
    }

    /**
     * {@inheritDoc}
     *
     * @param name the collection's name
     * @return its books
     */
    @Override
    public DtoHadithBooks getBooks(String name) {
        Optional<Keyed<DtoHadithCollection>> mine = own.find(name);
        if (mine.isPresent()) {
            return new DtoHadithBooks(mine.get().value(), own.sections(mine.get().id()).stream()
                    .map(Keyed::value).toList(), HadithBookReader.OPENITI);
        }
        Keyed<DtoHadithCollection> c = findCollection(name);
        List<DtoHadithBook> books = sunnah.books(c.id()).stream().map(Keyed::value).filter(b -> b.hadithCount() > 0).toList();
        return new DtoHadithBooks(c.value(), books, HadithMapper.SUNNAH_COM);
    }

    /**
     * {@inheritDoc}
     *
     * @param name the collection's name
     * @param book the book's number
     * @param page the page, from 0
     * @param size the page's size
     * @return the page
     */
    @Override
    public DtoCollectionHadithPage getHadiths(String name, String book, int page, int size) {
        Optional<Keyed<DtoHadithCollection>> mine = own.find(name);
        if (mine.isPresent()) {
            Keyed<DtoHadithBook> section = own.sections(mine.get().id()).stream()
                    .filter(s -> s.value().number().equals(book)).findFirst()
                    .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_HADITH_BOOK));
            List<Integer> items = own.items(section.id(), page, size);
            Map<Integer, DtoCollectionHadith> whole = own.hadiths(items);
            return new DtoCollectionHadithPage(mine.get().value(), section.value(), items.stream().map(whole::get).toList(),
                    page, size, section.value().hadithCount(), HadithBookReader.OPENITI);
        }
        Keyed<DtoHadithCollection> c = findCollection(name);
        Keyed<DtoHadithBook> b = sunnah.book(c.id(), book).orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_HADITH_BOOK));
        List<Integer> ids = sunnah.hadithsOfBook(b.id(), page, size);
        Map<Integer, DtoCollectionHadith> hadiths = hadiths(ids);
        return new DtoCollectionHadithPage(c.value(), b.value(), ids.stream().map(hadiths::get).toList(), page, size,
                b.value().hadithCount(), HadithMapper.SUNNAH_COM);
    }

    /**
     * {@inheritDoc}
     *
     * @param query the words, or a number
     * @param name  the collection's name, or {@code null}
     * @param book  the book's number, or {@code null}
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the page
     */
    @Override
    public DtoHadithSearch search(String query, String name, String book, int page, int size) {
        if (name != null && own.find(name).isEmpty()) {
            findCollection(name);
        }
        HadithSearchIndex.Found found = index.search(query, name, name == null ? null : book, page, size);
        Map<Integer, DtoCollectionHadith> theirs = hadiths(ids(found, false));
        Map<Integer, DtoCollectionHadith> mine = own.hadiths(ids(found, true));
        return new DtoHadithSearch(
                found.hits().stream().filter(h -> (h.place().own() ? mine : theirs).containsKey(h.id()))
                        .map(h -> new DtoHadithSearchHit(place(h.place()), (h.place().own() ? mine : theirs).get(h.id()))).toList(),
                page > 0 ? List.of() : found.books().stream().map(HadithCollectionRetrievalServiceImpl::place).toList(),
                found.counts().entrySet().stream().map(e -> new DtoHadithSearchCount(e.getKey(), e.getValue())).toList(),
                page, size, found.total(), HadithMapper.SUNNAH_COM);
    }

    /**
     * The rows of the hadiths found, of sunnah.com's collections or of the other books.
     *
     * @param found what was found
     * @param mine  whether those of the other books are asked for
     * @return their keys
     */
    private static List<Integer> ids(HadithSearchIndex.Found found, boolean mine) {
        return found.hits().stream().filter(h -> h.place().own() == mine).map(HadithSearchIndex.Hit::id).toList();
    }

    /**
     * {@inheritDoc}
     *
     * @return the lists
     */
    @Override
    public DtoHadithNameLists getNameLists() {
        List<DtoHadithNameList> lists = new ArrayList<>();
        nameList("tirmidhi", "3507", "دخل الجنة هو", "الرشيد الصبور", find("mishkat", "2288")).ifPresent(lists::add);
        nameList("ibnmajah", "3861", "دخل الجنة وهي", "الوتر الأحد الصمد", List.of()).ifPresent(lists::add);
        return new DtoHadithNameLists(lists, HadithMapper.SUNNAH_COM);
    }

    /**
     * {@inheritDoc}
     *
     * @param id  its row
     * @param own whether it is of a book that is not sunnah.com's
     * @return the chapter
     */
    @Override
    public Optional<DtoHadithChapter> getChapter(int id, boolean own) {
        if (own) {
            return this.own.chapter(id);
        }
        return sunnah.placeOfChapter(id).map(place -> {
            List<Integer> ids = sunnah.hadithsOfChapter(id);
            Map<Integer, DtoCollectionHadith> whole = hadiths(ids);
            return new DtoHadithChapter(place(place), sunnah.chapterTexts(id), ids.stream().map(whole::get).toList());
        });
    }

    /**
     * {@inheritDoc}
     *
     * @param id its row
     * @return the hadith, or empty when there is none
     */
    @Override
    public Optional<DtoHadithSearchHit> getHadith(int id) {
        return sunnah.placeOfHadith(id).map(place -> new DtoHadithSearchHit(place(place), hadiths(List.of(id)).get(id)));
    }

    /**
     * {@inheritDoc}
     *
     * @param id     its key, as the hadith gave it
     * @param locale the request's language
     * @return the explanations
     */
    @Override
    public DtoHadithExplanations getExplanations(int id, Locale locale) {
        List<DtoHadithExplanation> found = explanations.of(id, locale.getLanguage());
        if (found.isEmpty()) {
            throw new BaseException(ErrorCode.NOT_FOUND_HADITH);
        }
        return new DtoHadithExplanations(found);
    }

    /**
     * The Names one hadith lists.
     *
     * @param collection its collection's name
     * @param number     its number
     * @param before     the words just before the first Name
     * @param last       the words the list ends with
     * @param alsoIn     the same narration in another book
     * @return the list, or empty when the hadith is not stored or does not hold these words
     */
    private Optional<DtoHadithNameList> nameList(String collection, String number, String before, String last,
                                                 List<DtoHadithSearchHit> alsoIn) {
        return find(collection, number).stream().findFirst().flatMap(hit -> {
            List<String> names = hit.hadith().texts().stream().filter(t -> "ar".equals(t.language())).findFirst()
                    .map(t -> HadithNames.of(t.body(), before, last)).orElse(List.of());
            return names.isEmpty() ? Optional.empty() : Optional.of(new DtoHadithNameList(hit, names, alsoIn));
        });
    }

    /**
     * The hadith of a number.
     *
     * @param collection its collection's name
     * @param number     its number, exactly
     * @return it with its place; none when it is not stored
     */
    private List<DtoHadithSearchHit> find(String collection, String number) {
        List<HadithSearchIndex.Hit> found = index.search(number, collection, null, 0, 50).hits();
        Map<Integer, DtoCollectionHadith> hadiths = hadiths(found.stream().map(HadithSearchIndex.Hit::id).toList());
        return found.stream().map(h -> new DtoHadithSearchHit(place(h.place()), hadiths.get(h.id())))
                .filter(h -> h.hadith().number().equals(number)).limit(1).toList();
    }

    /**
     * Some hadiths, whole: every text with its grades, and the page on sunnah.com.
     *
     * @param ids their rows
     * @return row → hadith
     */
    private Map<Integer, DtoCollectionHadith> hadiths(List<Integer> ids) {
        Map<Integer, DtoCollectionHadith> whole = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            return whole;
        }
        Map<Integer, List<DtoHadithGrade>> grades = sunnah.grades(ids);
        Map<Integer, List<DtoCollectionHadithText>> texts = new HashMap<>();
        for (SunnahRepository.Text t : sunnah.texts(ids)) {
            texts.computeIfAbsent(t.hadith(), k -> new ArrayList<>()).add(new DtoCollectionHadithText(t.language(), t.chapterNumber(),
                    t.chapterTitle(), t.body(), grades.getOrDefault(t.id(), List.of()), t.urn(), null));
        }
        Set<Integer> explained = explanations.explained(ids);
        for (SunnahRepository.Hadith h : sunnah.hadiths(ids)) {
            List<DtoCollectionHadithText> all = texts.getOrDefault(h.id(), List.of());
            whole.put(h.id(), new DtoCollectionHadith(h.number(), h.chapter(), all, HadithMapper.sunnahComUrl(h.collection(), all), null,
                    explained.contains(h.id()) ? h.id() : null));
        }
        return whole;
    }

    /**
     * A book's response object, with its collection's titles.
     *
     * @param place the book, as the index holds it
     * @return the object
     */
    private static DtoHadithPlace place(HadithSearchIndex.Place place) {
        return new DtoHadithPlace(place.collection(), place.titleAr(), place.titleEn(), place.book());
    }

    /**
     * A book's response object, with its collection's titles.
     *
     * @param place the book and its collection
     * @return the object
     */
    private DtoHadithPlace place(SunnahRepository.PlaceOf place) {
        DtoHadithCollection c = findCollection(place.collection()).value();
        return new DtoHadithPlace(c.name(), c.titleAr(), c.titleEn(), sunnah.book(place.book()));
    }

    /**
     * A collection, or {@code NOT_FOUND_HADITH_COLLECTION}.
     *
     * @param name its name
     * @return the collection with its key
     */
    private Keyed<DtoHadithCollection> findCollection(String name) {
        return sunnah.collection(name).orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_HADITH_COLLECTION));
    }
}
