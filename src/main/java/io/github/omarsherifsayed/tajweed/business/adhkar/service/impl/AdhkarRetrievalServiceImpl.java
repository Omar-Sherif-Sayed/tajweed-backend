package io.github.omarsherifsayed.tajweed.business.adhkar.service.impl;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarBookCount;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapter;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapterSummary;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapters;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarSearch;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarSearchHit;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarSource;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarText;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarVirtue;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarVirtues;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoDhikr;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoDhikrSunnah;
import io.github.omarsherifsayed.tajweed.business.adhkar.search.AdhkarSearchIndex;
import io.github.omarsherifsayed.tajweed.business.adhkar.service.AdhkarRetrievalService;
import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookFootnote;
import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookPassage;
import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookTexts;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the tables of V1_7_0. Nothing of the book is changed: its texts are given as stored, the footnote marks and the
 * ﴿ ﴾ left in place; a Quran passage's words are cut from the Tanzil text of the {@code ayah} table by the word
 * numbers the import checked. Each text says whether it holds words of the Quran outside ﴿ ﴾ ({@link BookTexts}),
 * so that a client never hides their tashkeel.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdhkarRetrievalServiceImpl implements AdhkarRetrievalService {

    /** The book and its two sources (the author, 2026-12-07). */
    static final DtoAdhkarSource SOURCE = new DtoAdhkarSource("حصن المسلم من أذكار الكتاب والسنة",
            "سعيد بن علي بن وهف القحطاني", "https://binwahaf.com/ar/book/854/", "https://sunnah.com/hisn",
            "The book's notice: free to print and distribute, without deletion, addition or change — وقف لله تعالى");

    /** The last part of the book. */
    private static final int LAST_CHAPTER = 132;

    /** The first part (the preface). */
    private static final int FIRST_CHAPTER = -1;

    /** The part «فضل الذكر». */
    private static final int FADL_AL_DHIKR = 0;

    /** A footnote mark. */
    private static final Pattern MARK = Pattern.compile("⟦(\\d+):(\\d+)⟧");

    /** The columns of a footnote. */
    private static final String FOOTNOTES = "select pk_id, chapter_id, item_id, page, marker, text from hisn_footnote";

    /** The columns of a passage, with its surah's name. */
    private static final String PASSAGES = "select p.chapter_id, p.item_id, p.occurrence, p.surah_id, s.name_ar, "
            + "p.ayah_from, p.ayah_to, p.word_from, p.word_to from hisn_quran_passage p join surah s on s.pk_id = p.surah_id";

    /** The columns of a dhikr. */
    private static final String ITEMS = "select pk_id, chapter_id, number_in_chapter, page, text, repeat_count, "
            + "repeat_text, sunnah_hadith_number from hisn_item";

    /** The database. */
    private final JdbcTemplate jdbc;

    /** Joins a text with its footnotes and Quran passages. */
    private final BookTexts texts;

    /** Searches the texts of the books. */
    private final AdhkarSearchIndex index;

    /**
     * {@inheritDoc}
     *
     * @return the parts
     */
    @Override
    public DtoAdhkarChapters getChapters() {
        List<DtoAdhkarChapterSummary> list = jdbc.query("select c.pk_id, c.title, c.page, "
                + "(select count(*) from hisn_item i where i.chapter_id = c.pk_id) from hisn_chapter c order by c.pk_id",
                (rs, n) -> new DtoAdhkarChapterSummary(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getInt(4)));
        return new DtoAdhkarChapters(list, SOURCE);
    }

    /**
     * {@inheritDoc}
     *
     * @param number the part's number
     * @return the part
     */
    @Override
    public DtoAdhkarChapter getChapter(int number) {
        List<Map<String, Object>> found = jdbc.queryForList(
                "select pk_id, title, page, text from hisn_chapter where pk_id = ?", number);
        if (found.isEmpty()) {
            throw new BaseException(ErrorCode.NOT_FOUND_ADHKAR_CHAPTER);
        }
        Map<String, Object> c = found.getFirst();
        List<Map<String, Object>> items = jdbc.queryForList(ITEMS + " where chapter_id = ? order by pk_id", number);
        String ofItems = " in (select pk_id from hisn_item where chapter_id = ?)";
        List<BookFootnote> footnotes = footnotes(FOOTNOTES + " where chapter_id = ? or item_id" + ofItems, number, number);
        List<BookPassage> passages = passages(PASSAGES + " where p.chapter_id = ? or p.item_id" + ofItems, number, number);
        Map<String, DtoDhikrSunnah> sunnah = sunnah(items);
        List<DtoDhikr> dhikrs = new ArrayList<>();
        for (Map<String, Object> i : items) {
            dhikrs.add(dhikr(i, footnotes, passages, sunnah));
        }
        String intro = (String) c.get("text");
        DtoAdhkarText introText = intro == null ? null
                : texts.text(intro, BookTexts.own(footnotes, number, null), BookTexts.own(passages, number, null), 0);
        return new DtoAdhkarChapter(number, (String) c.get("title"), ((Number) c.get("page")).intValue(), introText,
                dhikrs, number > FIRST_CHAPTER ? number - 1 : null, number < LAST_CHAPTER ? number + 1 : null, SOURCE);
    }

    /**
     * {@inheritDoc}
     *
     * @return the virtues
     */
    @Override
    public DtoAdhkarVirtues getVirtues() {
        List<BookFootnote> footnotes = footnotes(FOOTNOTES);
        List<BookPassage> passages = passages(PASSAGES);
        Map<Integer, Map<String, Object>> items = new HashMap<>();
        for (Map<String, Object> i : jdbc.queryForList(ITEMS)) {
            items.put(((Number) i.get("pk_id")).intValue(), i);
        }
        Map<Integer, String> titles = new HashMap<>();
        String fadl = null;
        for (Map<String, Object> c : jdbc.queryForList("select pk_id, title, text from hisn_chapter")) {
            int n = ((Number) c.get("pk_id")).intValue();
            titles.put(n, (String) c.get("title"));
            if (n == FADL_AL_DHIKR) {
                fadl = (String) c.get("text");
            }
        }
        Map<Integer, BookFootnote> byId = new HashMap<>();
        footnotes.forEach(f -> byId.put(f.id(), f));
        List<DtoAdhkarVirtue> list = new ArrayList<>();
        for (Map<String, Object> v : jdbc.queryForList(
                "select position, kind, item_id, footnote_id from hisn_virtue order by position")) {
            int position = ((Number) v.get("position")).intValue();
            String kind = (String) v.get("kind");
            Number itemId = (Number) v.get("item_id");
            BookFootnote f = v.get("footnote_id") == null ? null : byId.get(((Number) v.get("footnote_id")).intValue());
            if ("FADL_AL_DHIKR".equals(kind)) {
                list.add(new DtoAdhkarVirtue(position, kind, FADL_AL_DHIKR, titles.get(FADL_AL_DHIKR), null,
                        piece(fadl, f, BookTexts.own(footnotes, FADL_AL_DHIKR, null),
                                BookTexts.own(passages, FADL_AL_DHIKR, null))));
            } else if (f != null) {
                Map<String, Object> owner = items.get(f.item());
                int chapter = ((Number) owner.get("chapter_id")).intValue();
                list.add(new DtoAdhkarVirtue(position, kind, chapter, titles.get(chapter), f.item(),
                        new DtoAdhkarText(f.text(), List.of(), List.of(), texts.holdsQuranWording(f.text()))));
            } else {
                int item = itemId.intValue();
                Map<String, Object> i = items.get(item);
                int chapter = ((Number) i.get("chapter_id")).intValue();
                list.add(new DtoAdhkarVirtue(position, kind, chapter, titles.get(chapter), item,
                        texts.text((String) i.get("text"), BookTexts.own(footnotes, null, item),
                                BookTexts.own(passages, null, item), 0)));
            }
        }
        return new DtoAdhkarVirtues(list, SOURCE);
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
    public DtoAdhkarSearch search(String query, String kind, String book, int page, int size) {
        AdhkarSearchIndex.Found found = index.search(query, kind, book, page, size);
        List<DtoAdhkarBookCount> counts = new ArrayList<>();
        found.counts().forEach((code, count) -> counts.add(AdhkarSearchIndex.HISN.equals(code)
                ? new DtoAdhkarBookCount(code, SOURCE.title(), SOURCE.author(), count)
                : jdbc.queryForObject("select title, author from book where code = ?",
                        (rs, n) -> new DtoAdhkarBookCount(code, rs.getString(1), rs.getString(2), count), code)));
        return new DtoAdhkarSearch(found.hits().stream().map(this::hit).toList(), page, size, found.total(), counts);
    }

    /**
     * A text found, with its footnotes and Quran passages.
     *
     * @param h whose it is
     * @return the text
     */
    private DtoAdhkarSearchHit hit(AdhkarSearchIndex.Hit h) {
        boolean hisn = AdhkarSearchIndex.HISN.equals(h.book());
        String table = hisn ? "hisn_item" : h.own() ? "book_chapter" : "book_item";
        String owner = h.own() ? "chapter_id = ?" : "item_id = ?";
        String text = jdbc.queryForObject("select text from " + table + " where pk_id = ?",
                String.class, h.id());
        List<BookFootnote> footnotes = footnotes((hisn ? FOOTNOTES
                : "select pk_id, chapter_id, item_id, page, position, text from book_footnote") + " where " + owner, h.id());
        List<BookPassage> passages = passages((hisn ? PASSAGES : PASSAGES.replace("hisn_", "book_")) + " where p." + owner,
                h.id());
        return new DtoAdhkarSearchHit(h.book(), h.chapter(), h.title(), h.number(), h.page(),
                texts.text(text, footnotes, passages, 0));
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
    private DtoDhikr dhikr(Map<String, Object> row, List<BookFootnote> footnotes, List<BookPassage> passages,
            Map<String, DtoDhikrSunnah> sunnah) {
        int n = ((Number) row.get("pk_id")).intValue();
        String number = (String) row.get("sunnah_hadith_number");
        DtoDhikrSunnah onSunnah = number == null ? null
                : sunnah.getOrDefault(number, new DtoDhikrSunnah(number, "https://sunnah.com/hisn:" + number, null));
        Number inChapter = (Number) row.get("number_in_chapter");
        Number count = (Number) row.get("repeat_count");
        return new DtoDhikr(n, inChapter == null ? null : inChapter.intValue(), ((Number) row.get("page")).intValue(),
                texts.text((String) row.get("text"), BookTexts.own(footnotes, null, n),
                        BookTexts.own(passages, null, n), 0),
                count == null ? null : count.intValue(), (String) row.get("repeat_text"), onSunnah);
    }

    /**
     * sunnah.com's entries of these adhkar, as far as the sync has fetched them: the page and the English text.
     *
     * @param items the adhkar's rows
     * @return number → entry
     */
    private Map<String, DtoDhikrSunnah> sunnah(List<Map<String, Object>> items) {
        List<Object> numbers = new ArrayList<>();
        items.forEach(i -> {
            if (i.get("sunnah_hadith_number") != null) {
                numbers.add(i.get("sunnah_hadith_number"));
            }
        });
        Map<String, DtoDhikrSunnah> map = new HashMap<>();
        if (numbers.isEmpty()) {
            return map;
        }
        String in = String.join(",", numbers.stream().map(x -> "?").toList());
        jdbc.query("select h.hadith_number, "
                + "(select t.urn from sunnah_hadith_text t where t.hadith_id = h.pk_id and t.urn is not null "
                + "order by case t.language when 'en' then 0 else 1 end limit 1), "
                + "(select t.body from sunnah_hadith_text t where t.hadith_id = h.pk_id and t.language = 'en') "
                + "from sunnah_hadith h join sunnah_collection c on c.pk_id = h.collection_id "
                + "where c.name = 'hisn' and h.hadith_number in (" + in + ")", rs -> {
                    String number = rs.getString(1);
                    Object urn = rs.getObject(2);
                    map.put(number, new DtoDhikrSunnah(number, urn != null ? "https://sunnah.com/urn/" + urn
                            : "https://sunnah.com/hisn:" + number, rs.getString(3)));
                }, numbers.toArray());
        return map;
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
    private DtoAdhkarText piece(String text, BookFootnote footnote, List<BookFootnote> footnotes,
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

    /**
     * Reads footnotes.
     *
     * @param sql  the query over {@link #FOOTNOTES}
     * @param args its arguments
     * @return the footnotes
     */
    private List<BookFootnote> footnotes(String sql, Object... args) {
        return jdbc.query(sql, (rs, n) -> new BookFootnote(rs.getInt(1), (Integer) rs.getObject(2),
                (Integer) rs.getObject(3), rs.getInt(4), rs.getInt(5), rs.getString(6)), args);
    }

    /**
     * Reads passages.
     *
     * @param sql  the query over {@link #PASSAGES}
     * @param args its arguments
     * @return the passages
     */
    private List<BookPassage> passages(String sql, Object... args) {
        return jdbc.query(sql, (rs, n) -> new BookPassage((Integer) rs.getObject(1), (Integer) rs.getObject(2),
                rs.getInt(3), rs.getInt(4), rs.getString(5), rs.getInt(6), rs.getInt(7), (Integer) rs.getObject(8),
                (Integer) rs.getObject(9)), args);
    }
}
