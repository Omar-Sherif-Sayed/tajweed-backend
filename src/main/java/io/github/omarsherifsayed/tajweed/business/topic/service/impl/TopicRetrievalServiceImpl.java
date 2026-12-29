package io.github.omarsherifsayed.tajweed.business.topic.service.impl;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarAyah;
import io.github.omarsherifsayed.tajweed.business.adhkar.text.BookTexts;
import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.service.HadithCollectionRetrievalService;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.tafsir.mapper.TafsirMapper;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopic;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicBook;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicGroup;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassagePage;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicScholarChapter;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicStation;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicStationSummary;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicSummary;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicSurah;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopics;
import io.github.omarsherifsayed.tajweed.business.topic.service.TopicRetrievalService;
import io.github.omarsherifsayed.tajweed.business.topic.text.ExplanationWords;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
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
 * Reads the topics, and the texts they point to from the tables they are kept in: the ayahs from the Tanzil text, the
 * explanations from the tafsir, the chapters through the hadith module.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TopicRetrievalServiceImpl implements TopicRetrievalService {

    /** The subjects shown. */
    private static final String SHOWN = "t.status = 'REVIEWED' and exists (select 1 from topic_station s where s.topic_id = t.pk_id)";

    /** The chapters of a subject's stations, each with its book and its hadiths counted; the two Sahihs' order comes first. */
    private static final String CHAPTERS = "select s.position station, l.name, "
            + "(select title from sunnah_collection_text x where x.collection_id = l.pk_id and x.language = 'ar') title_ar, "
            + "(select title from sunnah_collection_text x where x.collection_id = l.pk_id and x.language = 'en') title_en, "
            + "l.position book_order, c.position, (select count(*) from sunnah_hadith h where h.chapter_id = c.sunnah_chapter_id) hadiths "
            + "from topic_station_chapter c join topic_station s on s.pk_id = c.station_id "
            + "join sunnah_chapter ch on ch.pk_id = c.sunnah_chapter_id join sunnah_book b on b.pk_id = ch.book_id "
            + "join sunnah_collection l on l.pk_id = b.collection_id where s.topic_id = ? "
            + "union all select s.position, replace(lower(k.code), '_', '-'), k.title, null, 1000 + k.pk_id, c.position, "
            + "(select count(*) from hadith_item i where i.chapter_id = c.hadith_chapter_id) "
            + "from topic_station_chapter c join topic_station s on s.pk_id = c.station_id "
            + "join hadith_chapter ch on ch.pk_id = c.hadith_chapter_id join hadith_section e on e.pk_id = ch.section_id "
            + "join hadith_book k on k.pk_id = e.book_id where s.topic_id = ? order by station, position";

    /** A passage's columns. */
    private static final String PASSAGE = "select y.surah_id, u.name_ar, y.ayah_from, y.ayah_to, y.tafsir_id from topic_ayah y "
            + "join surah u on u.pk_id = y.surah_id where y.topic_id = ? and y.kind = ? ";

    /** The database. */
    private final JdbcTemplate jdbc;

    /** Reads the chapters. */
    private final HadithCollectionRetrievalService hadiths;

    /**
     * A subject's row.
     *
     * @param id     its key
     * @param code   its code
     * @param name   its Arabic name
     * @param group  its group's code
     * @param groupName the group's Arabic name
     */
    private record Topic(int id, String code, String name, String group, String groupName) {
    }

    /**
     * A chapter's book.
     *
     * @param station the station's place
     * @param order   the book's order among the books
     * @param book    the book, with the chapter's hadiths
     */
    private record InBook(int station, int order, DtoTopicBook book) {
    }

    /**
     * {@inheritDoc}
     *
     * @return the groups
     */
    @Override
    public DtoTopics getTopics() {
        Map<String, DtoTopicGroup> groups = new LinkedHashMap<>();
        for (Topic t : topics("order by g.position, t.position")) {
            groups.computeIfAbsent(t.group(), k -> new DtoTopicGroup(t.group(), t.groupName(), new ArrayList<>()))
                    .topics().add(summary(t));
        }
        return new DtoTopics(List.copyOf(groups.values()));
    }

    /**
     * {@inheritDoc}
     *
     * @param code its code
     * @return the subject
     */
    @Override
    public DtoTopic getTopic(String code) {
        Topic t = find(code);
        List<InBook> books = books(t);
        Map<Integer, Integer> quoted = new LinkedHashMap<>();
        jdbc.query("select s.position, count(*) from topic_ayah y join topic_station s on s.pk_id = y.station_id "
                + "where y.topic_id = ? and y.kind = 'CHAPTER' group by s.position", rs -> {
                    quoted.put(rs.getInt(1), rs.getInt(2));
                }, t.id());
        List<DtoTopicStationSummary> stations = jdbc.query("select position, title from topic_station where topic_id = ? "
                + "order by position", (rs, n) -> {
                    List<InBook> own = books.stream().filter(b -> b.station() == n + 1).toList();
                    return new DtoTopicStationSummary(rs.getInt(1), rs.getString(2), sum(own), quoted.getOrDefault(rs.getInt(1), 0),
                            together(own));
                }, t.id());
        List<DtoTopicSurah> surahs = jdbc.query("select surah_id, sum(ayah_to - ayah_from + 1) from topic_ayah where topic_id = ? "
                + "and station_id is null and kind = 'TAFSIR' group by surah_id order by surah_id",
                (rs, n) -> new DtoTopicSurah(rs.getInt(1), rs.getInt(2)), t.id());
        return new DtoTopic(summary(t), t.groupName(), stations, together(books), tafsirName(t.id()), surahs, links(t, 0));
    }

    /**
     * {@inheritDoc}
     *
     * @param code     the subject's code
     * @param position the station's place, from 1
     * @return the station
     */
    @Override
    public DtoTopicStation getStation(String code, int position) {
        Topic t = find(code);
        List<String> path = jdbc.queryForList("select title from topic_station where topic_id = ? order by position",
                String.class, t.id());
        if (position < 1 || position > path.size()) {
            throw new BaseException(ErrorCode.NOT_FOUND_TOPIC);
        }
        Integer station = jdbc.queryForObject("select pk_id from topic_station where topic_id = ? and position = ?", Integer.class,
                t.id(), position);
        List<DtoTopicPassage> quoted = passages(true, PASSAGE + "and y.station_id = ? order by y.pk_id", t.id(), "CHAPTER", station);
        List<DtoTopicPassage> explained = passages(true, PASSAGE + "and y.station_id = ? and not exists (select 1 from topic_ayah q "
                + "where q.station_id = y.station_id and q.kind = 'CHAPTER' and q.surah_id = y.surah_id and q.ayah_from <= y.ayah_from "
                + "and q.ayah_to >= y.ayah_to) order by y.surah_id, y.ayah_from", t.id(), "TAFSIR", station);
        List<DtoHadithChapter> chapters = new ArrayList<>();
        jdbc.query("select coalesce(sunnah_chapter_id, hadith_chapter_id), hadith_chapter_id is not null from topic_station_chapter "
                + "where station_id = ? and num_nonnulls(sunnah_chapter_id, hadith_chapter_id) = 1 order by position",
                (rs, n) -> new Object[] {rs.getInt(1), rs.getBoolean(2)}, station)
                .forEach(c -> hadiths.getChapter((Integer) c[0], (Boolean) c[1]).ifPresent(chapters::add));
        List<DtoTopicScholarChapter> scholars = jdbc.query("select b.code, b.title, b.author, d.position, d.title from topic_station_chapter c "
                + "join dua_chapter d on d.pk_id = c.dua_chapter_id join dua_book b on b.pk_id = d.book_id where c.station_id = ? "
                + "order by c.position", (rs, n) -> new DtoTopicScholarChapter(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getInt(4), rs.getString(5)), station);
        List<DtoCredit> credits = Stream.of(
                Optional.of(TafsirMapper.QURAN_FOUNDATION).filter(c -> !quoted.isEmpty() || !explained.isEmpty()),
                Optional.of(HadithMapper.SUNNAH_COM).filter(c -> !chapters.isEmpty())).flatMap(Optional::stream).toList();
        return new DtoTopicStation(summary(t), position, path.get(position - 1), path, quoted, tafsirName(t.id()), explained, chapters, scholars,
                links(t, station), credits);
    }

    /**
     * {@inheritDoc}
     *
     * @param code  the subject's code
     * @param surah one surah, or {@code null} for all
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the page
     */
    @Override
    public DtoTopicPassagePage getAyahs(String code, Integer surah, int page, int size) {
        Topic t = find(code);
        String of = "and y.station_id is null and (?::int is null or y.surah_id = ?::int) ";
        int total = jdbc.queryForObject("select count(*) from topic_ayah y where y.topic_id = ? and y.kind = 'TAFSIR' " + of,
                Integer.class, t.id(), surah, surah);
        return new DtoTopicPassagePage(tafsirName(t.id()), passages(true, PASSAGE + of + "order by y.surah_id, y.ayah_from limit ? "
                + "offset ?", t.id(), "TAFSIR", surah, surah, size, (long) page * size), page, size, total,
                TafsirMapper.QURAN_FOUNDATION);
    }

    /**
     * The subjects shown.
     *
     * @param rest the rest of the query: a condition, an order
     * @param args its values
     * @return the subjects
     */
    private List<Topic> topics(String rest, Object... args) {
        return jdbc.query("select t.pk_id, t.code, t.name_ar, g.code, g.name_ar from topic t join topic_group g "
                + "on g.pk_id = t.group_id where " + SHOWN + " " + rest, (rs, n) -> new Topic(rs.getInt(1), rs.getString(2),
                rs.getString(3), rs.getString(4), rs.getString(5)), args);
    }

    /**
     * A subject shown, or {@code NOT_FOUND_TOPIC}.
     *
     * @param code its code
     * @return the subject
     */
    private Topic find(String code) {
        return topics("and t.code = ?", code).stream().findFirst()
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_TOPIC));
    }

    /**
     * A subject, counted.
     *
     * @param t the subject
     * @return the response object
     */
    private DtoTopicSummary summary(Topic t) {
        Map<String, Object> counts = jdbc.queryForMap("select (select count(*) from topic_station where topic_id = ?) stations, "
                + "(select count(distinct (surah_id, ayah_from, ayah_to)) from topic_ayah where topic_id = ? and kind = 'CHAPTER' "
                + "and station_id is not null) passages", t.id(), t.id());
        return new DtoTopicSummary(t.code(), t.name(), ((Number) counts.get("stations")).intValue(), sum(books(t)),
                ((Number) counts.get("passages")).intValue(), passages(false, PASSAGE + "and y.station_id is null", t.id(), "CHAPTER")
                .stream().findFirst().orElse(null));
    }

    /**
     * The books of a subject's chapters, a row for each chapter.
     *
     * @param t the subject
     * @return the rows, by the stations' order
     */
    private List<InBook> books(Topic t) {
        return jdbc.query(CHAPTERS, (rs, n) -> new InBook(rs.getInt("station"), rs.getInt("book_order"), new DtoTopicBook(
                rs.getString("name"), rs.getString("title_ar"), rs.getString("title_en"), rs.getInt("hadiths"))), t.id(), t.id());
    }

    /**
     * The hadiths of some chapters.
     *
     * @param chapters the chapters
     * @return their number
     */
    private static int sum(List<InBook> chapters) {
        return chapters.stream().mapToInt(c -> c.book().hadiths()).sum();
    }

    /**
     * The books of some chapters, each once with its hadiths together.
     *
     * @param chapters the chapters
     * @return the books, in their order
     */
    private static List<DtoTopicBook> together(List<InBook> chapters) {
        Map<String, DtoTopicBook> books = new LinkedHashMap<>();
        chapters.stream().sorted((a, b) -> Integer.compare(a.order(), b.order())).map(InBook::book).forEach(b ->
                books.merge(b.name(), b, (x, y) -> new DtoTopicBook(x.name(), x.titleAr(), x.titleEn(), x.hadiths() + y.hadiths())));
        return List.copyOf(books.values());
    }

    /**
     * The subjects linked to a subject or to one of its stations.
     *
     * @param t       the subject
     * @param station the station's key, or 0 for the whole subject
     * @return those shown, in their order
     */
    private List<DtoTopicSummary> links(Topic t, int station) {
        return jdbc.queryForList("select x.code from topic_link l join topic x on x.pk_id = l.linked_topic_id where l.topic_id = ? "
                + "and coalesce(l.station_id, 0) = ? order by l.position", String.class, t.id(), station).stream()
                .flatMap(code -> topics("and t.code = ?", code).stream()).map(this::summary).toList();
    }

    /**
     * The name of the book whose explanations name a subject.
     *
     * @param topic the subject's key
     * @return its Arabic name, or {@code null} when it was not fetched yet
     */
    private String tafsirName(int topic) {
        return jdbc.queryForList("select f.name_ar from tafsir f where f.pk_id = (select max(tafsir_id) from topic_ayah "
                + "where topic_id = ?)", String.class, topic).stream().findFirst().orElse(null);
    }

    /**
     * Passages with their ayahs.
     *
     * @param explained whether their explanations are asked for
     * @param sql       the query, with {@link #PASSAGE}
     * @param args      its values
     * @return the passages
     */
    private List<DtoTopicPassage> passages(boolean explained, String sql, Object... args) {
        return jdbc.query(sql, (rs, n) -> passage(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getInt(4), explained), args);
    }

    /**
     * A passage from the Tanzil text; the basmala stored before a surah's first ayah is not part of the ayah.
     *
     * @param surah     the surah
     * @param name      its name
     * @param from      the first ayah
     * @param to        the last ayah
     * @param explained whether its explanation is asked for
     * @return the passage
     */
    private DtoTopicPassage passage(int surah, String name, int from, int to, boolean explained) {
        List<DtoAdhkarAyah> ayahs = jdbc.query("select number_in_surah, text_uthmani, basmala_word_count from ayah "
                + "where surah_id = ? and number_in_surah between ? and ? order by number_in_surah", (rs, n) -> new DtoAdhkarAyah(
                rs.getInt(1), rs.getInt(3) > 0 ? BookTexts.words(rs.getString(2), rs.getInt(3) + 1, null) : rs.getString(2), true, true),
                surah, from, to);
        Map<String, String> tafsir = new LinkedHashMap<>();
        if (explained) {
            jdbc.queryForList("select t.text from tafsir_text t join ayah a on a.pk_id = t.ayah_id join ayah z on z.pk_id = t.ayah_to_id "
                    + "where t.tafsir_id = (select max(tafsir_id) from topic_ayah) and a.surah_id = ? and a.number_in_surah <= ? "
                    + "and z.number_in_surah >= ? order by t.ayah_id", String.class, surah, to, from)
                    .forEach(x -> tafsir.putIfAbsent(ExplanationWords.letters(x), x));
        }
        return new DtoTopicPassage(surah, name, from, to, ayahs, List.copyOf(tafsir.values()));
    }
}
