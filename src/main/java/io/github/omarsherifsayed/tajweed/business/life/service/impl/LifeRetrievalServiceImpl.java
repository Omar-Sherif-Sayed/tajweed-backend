package io.github.omarsherifsayed.tajweed.business.life.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.service.HadithCollectionRetrievalService;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLife;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeBook;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeChapter;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeDate;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeGroup;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeGroupHadith;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeLink;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeName;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePart;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePartPage;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePassage;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePlace;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeSummary;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLives;
import io.github.omarsherifsayed.tajweed.business.life.service.LifePart;
import io.github.omarsherifsayed.tajweed.business.life.service.LifeRetrievalService;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.tafsir.mapper.TafsirMapper;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicScholarChapter;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicSurah;
import io.github.omarsherifsayed.tajweed.business.topic.service.PassageRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the Lives, and the texts they point to from the tables they are kept in: the ayahs from the Tanzil text, the chapters of hadith
 * through the hadith module, the scholars' chapters by their titles and their opening words.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LifeRetrievalServiceImpl implements LifeRetrievalService {

    /** The book whose chapters the prophets' stories are. */
    private static final String STORIES = "QISAS_ANBIYA";

    /** The book the Seerah follows. */
    private static final String SEERAH = "SIRA_IBN_HISHAM";

    /** Its chapters that list Companions by name: those of al-Aqabah, of Badr, the martyrs of Uhud, and the Mothers of the Believers. */
    private static final List<Integer> LISTS = List.of(109, 147, 148, 163, 260);

    /** How many letters of a chapter's beginning are given at most. */
    private static final int OPENING = 260;

    /** The columns of a scholar's chapter by its title. */
    private static final String TITLE = "select b.code, b.title, b.author, d.position, d.title from dua_chapter d "
            + "join dua_book b on b.pk_id = d.book_id ";

    /** The database. */
    private final JdbcTemplate jdbc;

    /** Reads the hadiths. */
    private final HadithCollectionRetrievalService hadiths;

    /** Reads the passages of the Quran. */
    private final PassageRetrievalService passages;

    /**
     * {@inheritDoc}
     *
     * @return the parts
     */
    @Override
    public DtoLives getLives() {
        return new DtoLives(Arrays.stream(LifePart.values()).map(this::part).toList());
    }

    /**
     * {@inheritDoc}
     *
     * @param path its name in the address
     * @return the part
     */
    @Override
    public DtoLifePartPage getPart(String path) {
        LifePart part = find(path);
        List<DtoLifeGroupHadith> opening = new ArrayList<>();
        jdbc.query("select g.code, h.sunnah_hadith_id from life_group_hadith h join life_group g on g.pk_id = h.group_id where g.part = ? "
                + "order by g.position, h.position", (rs, n) -> Map.entry(rs.getString(1), rs.getInt(2)), part.name())
                .forEach(e -> hadiths.getHadith(e.getValue()).ifPresent(h -> opening.add(new DtoLifeGroupHadith(e.getKey(), h))));
        List<DtoTopicScholarChapter> chapters = switch (part) {
            case PROPHET -> titles("where b.code = ? and not exists (select 1 from life_chapter c join life l on l.pk_id = c.life_id "
                    + "where c.dua_chapter_id = d.pk_id and l.part = 'PROPHET')", STORIES);
            case SEERAH -> titles("where b.code = ?", SEERAH);
            case COMPANION -> titles("where b.code = ?", SEERAH).stream().filter(c -> LISTS.contains(c.number())).toList();
            case SCHOLAR -> List.of();
        };
        return new DtoLifePartPage(part(part), opening, links(part, null), chapters);
    }

    /**
     * {@inheritDoc}
     *
     * @param path its part's name in the address
     * @param code its code
     * @return the life
     */
    @Override
    public DtoLife getLife(String path, String code) {
        LifePart part = find(path);
        DtoLifePart whole = part(part);
        List<DtoLifeSummary> lives = whole.lives();
        int at = lives.stream().map(DtoLifeSummary::code).toList().indexOf(code);
        if (at < 0) {
            throw new BaseException(ErrorCode.NOT_FOUND_LIFE);
        }
        DtoLifeSummary life = lives.get(at);
        int id = jdbc.queryForObject("select pk_id from life where part = ? and code = ?", Integer.class, part.name(), code);
        List<DtoLifeName> stage = part == LifePart.SEERAH
                ? lives.stream().filter(l -> l.groups().equals(life.groups())).map(LifeRetrievalServiceImpl::name).toList() : List.of();
        List<DtoTopicPassage> named = jdbc.query("select surah_id, ayah from life_ayah where life_id = ? order by surah_id, ayah",
                (rs, n) -> passages.getPassage(rs.getInt(1), rs.getInt(2), rs.getInt(2), true), id);
        List<DtoHadithChapter> hadithChapters = new ArrayList<>();
        jdbc.query("select coalesce(sunnah_chapter_id, hadith_chapter_id), hadith_chapter_id is not null from life_chapter "
                + "where life_id = ? and dua_chapter_id is null order by position",
                (rs, n) -> Map.entry(rs.getInt(1), rs.getBoolean(2)), id)
                .forEach(c -> hadiths.getChapter(c.getKey(), c.getValue()).ifPresent(hadithChapters::add));
        List<DtoCredit> credits = Stream.of(
                Optional.of(TafsirMapper.QURAN_FOUNDATION).filter(c -> !named.isEmpty()),
                Optional.of(HadithMapper.SUNNAH_COM).filter(c -> !hadithChapters.isEmpty())).flatMap(Optional::stream).toList();
        return new DtoLife(part.getPath(), life, whole.groups().stream().filter(g -> life.groups().contains(g.code())).toList(), at + 1,
                lives.size(), stage, at == 0 ? null : name(lives.get(at - 1)), at + 1 == lives.size() ? null : name(lives.get(at + 1)),
                named, quoted(id), hadithChapters, chapters(id), links(part, code), passages.getTafsirName(), credits);
    }

    /**
     * {@inheritDoc}
     *
     * @param surah the surah
     * @param from  the first ayah
     * @param to    the last ayah
     * @return the passage
     */
    @Override
    public DtoLifePassage getPassage(int surah, int from, int to) {
        return new DtoLifePassage(passages.getTafsirName(), passages.getPassage(surah, from, to, true), TafsirMapper.QURAN_FOUNDATION);
    }

    /**
     * The part an address asks for, or {@code NOT_FOUND_LIFE}.
     *
     * @param path its name there
     * @return the part
     */
    private static LifePart find(String path) {
        return LifePart.of(path).orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_LIFE));
    }

    /**
     * A life by its name.
     *
     * @param life the life
     * @return the name with its code
     */
    private static DtoLifeName name(DtoLifeSummary life) {
        return new DtoLifeName(life.code(), life.nameAr());
    }

    /**
     * A part with its groups and its lives, counted.
     *
     * @param part the part
     * @return the response object
     */
    private DtoLifePart part(LifePart part) {
        List<DtoLifeGroup> groups = jdbc.query("select code, name_ar, chapter_from, chapter_to from life_group where part = ? order by position",
                (rs, n) -> new DtoLifeGroup(rs.getString(1), rs.getString(2), rs.getObject(3, Integer.class), rs.getObject(4, Integer.class)),
                part.name());
        String of = "join life l on l.pk_id = x.life_id where l.part = '" + part.name() + "' and l.status = 'REVIEWED' ";
        Map<Integer, List<String>> in = grouped("select x.life_id, g.code from life_group_member x join life_group g on g.pk_id = x.group_id "
                + of + "order by g.position", (rs, n) -> rs.getString(2));
        Map<Integer, List<int[]>> counts = grouped("select x.life_id, count(x.dua_chapter_id), "
                + "coalesce(sum((select count(*) from sunnah_hadith h where h.chapter_id = x.sunnah_chapter_id) "
                + "+ (select count(*) from hadith_item i where i.chapter_id = x.hadith_chapter_id)), 0) from life_chapter x " + of
                + "group by x.life_id", (rs, n) -> new int[] {rs.getInt(2), rs.getInt(3)});
        Map<Integer, List<DtoTopicSurah>> surahs = grouped("select x.life_id, x.surah_id, sum(x.times) from life_ayah x " + of
                + "group by x.life_id, x.surah_id order by x.surah_id", (rs, n) -> new DtoTopicSurah(rs.getInt(2), rs.getInt(3)));
        Map<Integer, List<DtoLifeDate>> dates = grouped("select x.life_id, b.code, b.author, x.date_words from life_chapter x "
                + "join dua_chapter d on d.pk_id = x.dua_chapter_id join dua_book b on b.pk_id = d.book_id " + of
                + "and x.date_words is not null order by x.position",
                (rs, n) -> new DtoLifeDate(rs.getString(2), rs.getString(3), rs.getString(4)));
        Map<Integer, List<DtoLifeBook>> books = books(part, of);
        List<DtoLifeSummary> lives = jdbc.query("select pk_id, code, name_ar, died_ah from life where part = ? and status = 'REVIEWED' "
                + "order by position", (rs, n) -> {
                    int id = rs.getInt(1);
                    int[] count = counts.getOrDefault(id, List.of(new int[2])).getFirst();
                    return new DtoLifeSummary(rs.getString(2), rs.getString(3), rs.getObject(4, Integer.class), in.getOrDefault(id, List.of()),
                            count[1], count[0], surahs.getOrDefault(id, List.of()), dates.getOrDefault(id, List.of()),
                            books.getOrDefault(id, List.of()));
                }, part.name());
        return new DtoLifePart(part.getPath(), groups, lives);
    }

    /**
     * The books of a part's lives: a scholar's own, or those the chapters are of.
     *
     * @param part the part
     * @param of   the condition of the part, on the rows {@code x}
     * @return life → its books, in their order
     */
    private Map<Integer, List<DtoLifeBook>> books(LifePart part, String of) {
        String titleAr = "(select t.title from sunnah_collection_text t where t.collection_id = s.pk_id and t.language = 'ar')";
        String kind = "case when s.pk_id is not null or k.pk_id is not null then 'COLLECTION' when d.pk_id is not null then 'BOOK' else 'TAFSIR' end";
        String code = "coalesce(s.name, replace(lower(k.code), '_', '-'), d.code, t.pk_id::text)";
        String title = "coalesce(" + titleAr + ", k.title, d.title, t.name_ar)";
        String from = part == LifePart.SCHOLAR
                ? " from life_book x left join sunnah_collection s on s.pk_id = x.sunnah_collection_id "
                + "left join hadith_book k on k.pk_id = x.hadith_book_id left join dua_book d on d.pk_id = x.dua_book_id "
                + "left join tafsir t on t.pk_id = x.tafsir_id "
                : " from life_chapter x left join sunnah_chapter sc on sc.pk_id = x.sunnah_chapter_id "
                + "left join sunnah_book sb on sb.pk_id = sc.book_id left join sunnah_collection s on s.pk_id = sb.collection_id "
                + "left join hadith_chapter hc on hc.pk_id = x.hadith_chapter_id left join hadith_section hs on hs.pk_id = hc.section_id "
                + "left join hadith_book k on k.pk_id = hs.book_id left join dua_chapter dc on dc.pk_id = x.dua_chapter_id "
                + "left join dua_book d on d.pk_id = dc.book_id left join tafsir t on false ";
        return grouped("select x.life_id, " + kind + ", " + code + ", min(" + title + ")" + from + of + "group by 1, 2, 3 order by min(x.position)",
                (rs, n) -> new DtoLifeBook(rs.getString(2), rs.getString(3), rs.getString(4).replaceAll("\\p{Cf}", "").strip()));
    }

    /**
     * Rows by the life they are of.
     *
     * @param sql the query; its first column is the life
     * @param row reads a row
     * @param <T> what a row is read as
     * @return life → its rows, in the query's order
     */
    private <T> Map<Integer, List<T>> grouped(String sql, org.springframework.jdbc.core.RowMapper<T> row) {
        Map<Integer, List<T>> lives = new LinkedHashMap<>();
        jdbc.query(sql, rs -> {
            lives.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(row.mapRow(rs, rs.getRow()));
        });
        return lives;
    }

    /**
     * The kinships the Quran states.
     *
     * @param part the part
     * @param code one life, on either side, or {@code null} for all
     * @return the kinships, in the order of the list
     */
    private List<DtoLifeLink> links(LifePart part, String code) {
        return jdbc.query("select a.code, a.name_ar, b.code, b.name_ar, k.kind, k.surah_id, k.ayah from life_link k "
                + "join life a on a.pk_id = k.life_id join life b on b.pk_id = k.linked_life_id where a.part = ? "
                + "and a.status = 'REVIEWED' and b.status = 'REVIEWED' and (?::text is null or ?::text in (a.code, b.code)) order by k.pk_id",
                (rs, n) -> new DtoLifeLink(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                passages.getPassage(rs.getInt(6), rs.getInt(7), rs.getInt(7), false)), part.name(), code, code);
    }

    /**
     * Chapters by their titles.
     *
     * @param where the condition
     * @param book  the book's code
     * @return the chapters, in the book's order
     */
    private List<DtoTopicScholarChapter> titles(String where, String book) {
        return jdbc.query(TITLE + where + " order by d.position", (rs, n) -> new DtoTopicScholarChapter(rs.getString(1), rs.getString(2),
                rs.getString(3), rs.getInt(4), rs.getString(5)), book);
    }

    /**
     * The scholars' chapters of a life, each with its first words and its length.
     *
     * @param life its row
     * @return the chapters, in their order
     */
    private List<DtoLifeChapter> chapters(int life) {
        return jdbc.query("select b.code, b.title, b.author, d.position, d.title, coalesce(d.text || ' ', '') "
                + "|| coalesce((select string_agg(i.text, ' ' order by i.position) from dua_item i where i.chapter_id = d.pk_id), '') "
                + "from life_chapter c join dua_chapter d on d.pk_id = c.dua_chapter_id join dua_book b on b.pk_id = d.book_id "
                + "where c.life_id = ? order by c.position", (rs, n) -> {
                    String text = rs.getString(6).strip();
                    return new DtoLifeChapter(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getString(5), opening(text),
                            text.isEmpty() ? 0 : text.split("\\s+").length);
                }, life);
    }

    /**
     * The first words of a text, none of them cut.
     *
     * @param text the text
     * @return its words up to {@value #OPENING} letters, on one line
     */
    static String opening(String text) {
        String line = text.replaceAll("\\s+", " ");
        return line.length() <= OPENING ? line : line.substring(0, Math.max(line.lastIndexOf(' ', OPENING), 0));
    }

    /**
     * The places of the Quran the first scholar's book quotes in a life's chapters: joined where they touch, in the order of the mushaf.
     *
     * @param life its row
     * @return the places
     */
    private List<DtoLifePlace> quoted(int life) {
        List<DtoLifePlace> places = new ArrayList<>();
        jdbc.query("select q.surah_id, u.name_ar, q.ayah_from, q.ayah_to from dua_quran_passage q "
                + "left join dua_item i on i.pk_id = q.item_id join dua_chapter d on d.pk_id = coalesce(q.chapter_id, i.chapter_id) "
                + "join surah u on u.pk_id = q.surah_id where d.pk_id in (select dua_chapter_id from life_chapter where life_id = ?) "
                + "and d.book_id = (select f.book_id from life_chapter c join dua_chapter f on f.pk_id = c.dua_chapter_id "
                + "where c.life_id = ? order by c.position limit 1) order by q.surah_id, q.ayah_from, q.ayah_to desc", rs -> {
                    DtoLifePlace next = new DtoLifePlace(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getInt(4));
                    DtoLifePlace last = places.isEmpty() ? null : places.getLast();
                    if (last != null && last.surah() == next.surah() && next.ayahFrom() <= last.ayahTo() + 1) {
                        places.set(places.size() - 1, new DtoLifePlace(last.surah(), last.surahName(), last.ayahFrom(),
                                Math.max(last.ayahTo(), next.ayahTo())));
                    } else {
                        places.add(next);
                    }
                }, life, life);
        return places;
    }
}
