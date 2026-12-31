package io.github.omarsherifsayed.tajweed.business.hadith.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadith;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithPage;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithText;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBooks;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapterText;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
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

    /** The collections with their titles and the hadiths stored. */
    private static final String COLLECTIONS = "select c.pk_id, c.name, c.has_chapters, c.total_hadith, "
            + "(select title from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'ar') title_ar, "
            + "(select title from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'en') title_en, "
            + "(select short_intro from sunnah_collection_text t where t.collection_id = c.pk_id and t.language = 'en') "
            + "intro_en, (select count(*) from sunnah_hadith h where h.collection_id = c.pk_id) hadiths "
            + "from sunnah_collection c";

    /** A book with its names and the hadiths stored. */
    private static final String BOOK_COLUMNS = "select b.pk_id, b.book_number, b.hadith_start_number, b.hadith_end_number, "
            + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'ar') name_ar, "
            + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'en') name_en, "
            + "(select count(*) from sunnah_hadith h where h.book_id = b.pk_id) hadiths from sunnah_book b ";

    /** The books of a collection. */
    private static final String BOOKS = BOOK_COLUMNS + "where b.collection_id = ?";

    /** One book. */
    private static final String BOOK = BOOK_COLUMNS + "where b.pk_id = ?";

    /** The database. */
    private final JdbcTemplate jdbc;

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
        for (Map<String, Object> row : jdbc.queryForList(COLLECTIONS + " order by c.position")) {
            DtoHadithCollection c = collection(row);
            if (c.hadithCount() > 0) {
                list.add(c);
            }
        }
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
        Optional<HadithBookReader.Row<DtoHadithCollection>> mine = own.find(name);
        if (mine.isPresent()) {
            return new DtoHadithBooks(mine.get().value(), own.sections(mine.get().id()).stream()
                    .map(HadithBookReader.Row::value).toList(), HadithBookReader.OPENITI);
        }
        Map<String, Object> c = findCollection(name);
        List<DtoHadithBook> books = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(BOOKS + " order by b.position", c.get("pk_id"))) {
            DtoHadithBook b = book(row);
            if (b.hadithCount() > 0) {
                books.add(b);
            }
        }
        return new DtoHadithBooks(collection(c), books, HadithMapper.SUNNAH_COM);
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
        Optional<HadithBookReader.Row<DtoHadithCollection>> mine = own.find(name);
        if (mine.isPresent()) {
            HadithBookReader.Row<DtoHadithBook> section = own.sections(mine.get().id()).stream()
                    .filter(s -> s.value().number().equals(book)).findFirst()
                    .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_HADITH_BOOK));
            List<Integer> items = own.items(section.id(), page, size);
            Map<Integer, DtoCollectionHadith> whole = own.hadiths(items);
            return new DtoCollectionHadithPage(mine.get().value(), section.value(), items.stream().map(whole::get).toList(),
                    page, size, section.value().hadithCount(), HadithBookReader.OPENITI);
        }
        Map<String, Object> c = findCollection(name);
        List<Map<String, Object>> found = jdbc.queryForList(BOOKS + " and b.book_number = ?", c.get("pk_id"), book);
        if (found.isEmpty()) {
            throw new BaseException(ErrorCode.NOT_FOUND_HADITH_BOOK);
        }
        Map<String, Object> b = found.getFirst();
        List<Integer> ids = jdbc.queryForList("select pk_id from sunnah_hadith where book_id = ? "
                + "order by position limit ? offset ?", Integer.class, b.get("pk_id"), size, (long) page * size);
        Map<Integer, DtoCollectionHadith> hadiths = hadiths(ids);
        DtoHadithBook dtoBook = book(b);
        return new DtoCollectionHadithPage(collection(c), dtoBook, ids.stream().map(hadiths::get).toList(), page, size,
                dtoBook.hadithCount(), HadithMapper.SUNNAH_COM);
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
        List<Map<String, Object>> found = jdbc.queryForList("select b.pk_id book, c.name from sunnah_chapter ch "
                + "join sunnah_book b on b.pk_id = ch.book_id join sunnah_collection c on c.pk_id = b.collection_id "
                + "where ch.pk_id = ?", id);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        DtoHadithCollection c = collection(findCollection((String) found.getFirst().get("name")));
        DtoHadithBook b = book(jdbc.queryForMap(BOOK, found.getFirst().get("book")));
        List<DtoHadithChapterText> texts = jdbc.query("select language, chapter_number, chapter_title, intro "
                + "from sunnah_chapter_text where chapter_id = ? order by case language when 'ar' then 0 else 1 end, language",
                (rs, n) -> new DtoHadithChapterText(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)), id);
        List<Integer> ids = jdbc.queryForList("select pk_id from sunnah_hadith where chapter_id = ? order by position",
                Integer.class, id);
        Map<Integer, DtoCollectionHadith> whole = hadiths(ids);
        return Optional.of(new DtoHadithChapter(new DtoHadithPlace(c.name(), c.titleAr(), c.titleEn(), b), texts,
                ids.stream().map(whole::get).toList()));
    }

    /**
     * {@inheritDoc}
     *
     * @param id its row
     * @return the hadith, or empty when there is none
     */
    @Override
    public Optional<DtoHadithSearchHit> getHadith(int id) {
        return jdbc.queryForList("select h.book_id book, c.name from sunnah_hadith h join sunnah_collection c on c.pk_id = h.collection_id "
                + "where h.pk_id = ?", id).stream().findFirst().map(row -> {
                    DtoHadithCollection c = collection(findCollection((String) row.get("name")));
                    DtoHadithBook b = book(jdbc.queryForMap(BOOK, row.get("book")));
                    return new DtoHadithSearchHit(new DtoHadithPlace(c.name(), c.titleAr(), c.titleEn(), b), hadiths(List.of(id)).get(id));
                });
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
        Map<Integer, String[]> hadiths = new LinkedHashMap<>();
        Map<Integer, List<DtoHadithGrade>> grades = new LinkedHashMap<>();
        Map<Integer, List<Object[]>> texts = new LinkedHashMap<>();
        if (!ids.isEmpty()) {
            String in = String.join(",", ids.stream().map(String::valueOf).toList());
            jdbc.query("select h.pk_id, h.hadith_number, ch.chapter_key, c.name from sunnah_hadith h "
                    + "join sunnah_collection c on c.pk_id = h.collection_id "
                    + "left join sunnah_chapter ch on ch.pk_id = h.chapter_id where h.pk_id in (" + in + ")", rs -> {
                        hadiths.put(rs.getInt(1), new String[] {rs.getString(2), rs.getString(3), rs.getString(4)});
                    });
            jdbc.query("select g.hadith_text_id, g.graded_by, g.grade from sunnah_hadith_grade g "
                    + "join sunnah_hadith_text t on t.pk_id = g.hadith_text_id where t.hadith_id in (" + in + ") "
                    + "order by g.hadith_text_id, g.position", rs -> {
                        grades.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                                .add(new DtoHadithGrade(rs.getString(2), rs.getString(3)));
                    });
            jdbc.query("select t.hadith_id, t.pk_id, t.language, t.chapter_number, t.chapter_title, t.body, t.urn "
                    + "from sunnah_hadith_text t where t.hadith_id in (" + in + ") "
                    + "order by t.hadith_id, case t.language when 'ar' then 0 when 'en' then 1 else 2 end, t.language",
                    rs -> {
                        texts.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(new Object[] {
                            rs.getInt(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6),
                            rs.getObject(7) == null ? null : rs.getInt(7)});
                    });
        }
        Set<Integer> explained = explanations.explained(ids);
        Map<Integer, DtoCollectionHadith> whole = new LinkedHashMap<>();
        for (Map.Entry<Integer, String[]> h : hadiths.entrySet()) {
            List<DtoCollectionHadithText> all = new ArrayList<>();
            for (Object[] t : texts.getOrDefault(h.getKey(), List.of())) {
                all.add(new DtoCollectionHadithText((String) t[1], (String) t[2], (String) t[3], (String) t[4],
                        grades.getOrDefault((Integer) t[0], List.of()), (Integer) t[5], null));
            }
            whole.put(h.getKey(), new DtoCollectionHadith(h.getValue()[0], h.getValue()[1], all,
                    HadithMapper.sunnahComUrl(h.getValue()[2], all), null,
                    explained.contains(h.getKey()) ? h.getKey() : null));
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
     * A collection's row, or {@code NOT_FOUND_HADITH_COLLECTION}.
     *
     * @param name its name
     * @return the row
     */
    private Map<String, Object> findCollection(String name) {
        List<Map<String, Object>> found = jdbc.queryForList(COLLECTIONS + " where c.name = ?", name);
        if (found.isEmpty()) {
            throw new BaseException(ErrorCode.NOT_FOUND_HADITH_COLLECTION);
        }
        return found.getFirst();
    }

    /**
     * A collection's response object.
     *
     * @param row the row of {@link #COLLECTIONS}
     * @return the object
     */
    private static DtoHadithCollection collection(Map<String, Object> row) {
        return new DtoHadithCollection((String) row.get("name"), (String) row.get("title_ar"),
                (String) row.get("title_en"), (String) row.get("intro_en"), (Boolean) row.get("has_chapters"),
                ((Number) row.get("hadiths")).intValue(), (Integer) row.get("total_hadith"), null);
    }

    /**
     * A book's response object.
     *
     * @param row the row of {@link #BOOKS}
     * @return the object
     */
    private static DtoHadithBook book(Map<String, Object> row) {
        return new DtoHadithBook((String) row.get("book_number"), (String) row.get("name_ar"),
                (String) row.get("name_en"), (Integer) row.get("hadith_start_number"),
                (Integer) row.get("hadith_end_number"), ((Number) row.get("hadiths")).intValue());
    }
}
