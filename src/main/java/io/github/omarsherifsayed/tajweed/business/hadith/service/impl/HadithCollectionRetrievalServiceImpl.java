package io.github.omarsherifsayed.tajweed.business.hadith.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadith;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithPage;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoCollectionHadithText;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBook;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithBooks;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollection;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCollections;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithGrade;
import io.github.omarsherifsayed.tajweed.business.hadith.service.HadithCollectionRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    /** The books with their names and the hadiths stored. */
    private static final String BOOKS = "select b.pk_id, b.book_number, b.hadith_start_number, b.hadith_end_number, "
            + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'ar') name_ar, "
            + "(select name from sunnah_book_text t where t.book_id = b.pk_id and t.language = 'en') name_en, "
            + "(select count(*) from sunnah_hadith h where h.book_id = b.pk_id) hadiths from sunnah_book b "
            + "where b.collection_id = ?";

    /** The database. */
    private final JdbcTemplate jdbc;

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
        return new DtoHadithCollections(list, HadithMapper.SUNNAH_COM);
    }

    /**
     * {@inheritDoc}
     *
     * @param name the collection's name
     * @return its books
     */
    @Override
    public DtoHadithBooks getBooks(String name) {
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
        Map<String, Object> c = findCollection(name);
        List<Map<String, Object>> found = jdbc.queryForList(BOOKS + " and b.book_number = ?", c.get("pk_id"), book);
        if (found.isEmpty()) {
            throw new BaseException(ErrorCode.NOT_FOUND_HADITH_BOOK);
        }
        Map<String, Object> b = found.getFirst();
        Map<Integer, String[]> hadiths = new LinkedHashMap<>();
        jdbc.query("select h.pk_id, h.hadith_number, ch.chapter_key from sunnah_hadith h "
                + "left join sunnah_chapter ch on ch.pk_id = h.chapter_id where h.book_id = ? "
                + "order by h.position limit ? offset ?", rs -> {
                    hadiths.put(rs.getInt(1), new String[] {rs.getString(2), rs.getString(3)});
                }, b.get("pk_id"), size, (long) page * size);
        Map<Integer, List<DtoHadithGrade>> grades = new LinkedHashMap<>();
        Map<Integer, List<Object[]>> texts = new LinkedHashMap<>();
        if (!hadiths.isEmpty()) {
            String ids = String.join(",", hadiths.keySet().stream().map(String::valueOf).toList());
            jdbc.query("select g.hadith_text_id, g.graded_by, g.grade from sunnah_hadith_grade g "
                    + "join sunnah_hadith_text t on t.pk_id = g.hadith_text_id where t.hadith_id in (" + ids + ") "
                    + "order by g.hadith_text_id, g.position", rs -> {
                        grades.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                                .add(new DtoHadithGrade(rs.getString(2), rs.getString(3)));
                    });
            jdbc.query("select t.hadith_id, t.pk_id, t.language, t.chapter_number, t.chapter_title, t.body, t.urn "
                    + "from sunnah_hadith_text t where t.hadith_id in (" + ids + ") "
                    + "order by t.hadith_id, case t.language when 'ar' then 0 when 'en' then 1 else 2 end, t.language",
                    rs -> {
                        texts.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(new Object[] {
                            rs.getInt(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6),
                            rs.getObject(7) == null ? null : rs.getInt(7)});
                    });
        }
        List<DtoCollectionHadith> list = new ArrayList<>();
        for (Map.Entry<Integer, String[]> h : hadiths.entrySet()) {
            List<DtoCollectionHadithText> own = new ArrayList<>();
            for (Object[] t : texts.getOrDefault(h.getKey(), List.of())) {
                own.add(new DtoCollectionHadithText((String) t[1], (String) t[2], (String) t[3], (String) t[4],
                        grades.getOrDefault((Integer) t[0], List.of()), (Integer) t[5]));
            }
            list.add(new DtoCollectionHadith(h.getValue()[0], h.getValue()[1], own,
                    HadithMapper.sunnahComUrl(name, own)));
        }
        DtoHadithBook dtoBook = book(b);
        return new DtoCollectionHadithPage(collection(c), dtoBook, list, page, size, dtoBook.hadithCount(),
                HadithMapper.SUNNAH_COM);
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
                ((Number) row.get("hadiths")).intValue(), (Integer) row.get("total_hadith"));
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
