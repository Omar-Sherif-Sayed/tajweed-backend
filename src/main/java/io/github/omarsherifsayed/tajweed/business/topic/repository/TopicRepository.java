package io.github.omarsherifsayed.tajweed.business.topic.repository;

import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicBook;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicScholarPlace;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicSurah;
import io.github.omarsherifsayed.tajweed.business.topic.text.OpeningWords;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads the subjects ({@code topic*}): their stations, the chapters these lead to, and the ayahs.
 */
@Repository
@RequiredArgsConstructor
public class TopicRepository {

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

    /** The hadiths of the subjects' chapters; a condition on the subjects follows. */
    private static final String HADITHS = "select s.topic_id, sum((select count(*) from sunnah_hadith h "
            + "where h.chapter_id = c.sunnah_chapter_id) + (select count(*) from hadith_item i where i.chapter_id = c.hadith_chapter_id)) "
            + "from topic_station_chapter c join topic_station s on s.pk_id = c.station_id "
            + "where num_nonnulls(c.sunnah_chapter_id, c.hadith_chapter_id) = 1 and s.topic_id";

    /** A passage's columns. */
    private static final String PASSAGE = "select y.surah_id, u.name_ar, y.ayah_from, y.ayah_to, y.tafsir_id from topic_ayah y "
            + "join surah u on u.pk_id = y.surah_id where y.topic_id = ? and y.kind = ? ";

    /** The ayahs a tafsir names for a subject, outside its stations: of one surah, or of all when it is {@code null}; the surah is given twice. */
    private static final String EXPLAINED = "and y.station_id is null and (?::int is null or y.surah_id = ?::int) ";

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The subjects shown.
     *
     * @return the subjects, in the groups' order
     */
    public List<Topic> shown() {
        return topics("order by g.position, t.position");
    }

    /**
     * A subject shown.
     *
     * @param code its code
     * @return the subject, or nothing
     */
    public Optional<Topic> shown(String code) {
        return topics("and t.code = ?", code).stream().findFirst();
    }

    /**
     * The books of a subject's chapters of hadith, a row for each chapter.
     *
     * @param topic the subject's key
     * @return the rows, by the stations' order
     */
    public List<InBook> books(int topic) {
        return jdbc.query(CHAPTERS, (rs, n) -> new InBook(rs.getInt("station"), rs.getInt("book_order"), new DtoTopicBook(
                rs.getString("name"), rs.getString("title_ar"), rs.getString("title_en"), rs.getInt("hadiths"))), topic, topic);
    }

    /**
     * The stations of a subject.
     *
     * @param topic the subject's key
     * @return the stations, in order
     */
    public List<Station> stations(int topic) {
        return jdbc.query("select pk_id, position, title from topic_station where topic_id = ? order by position",
                (rs, n) -> new Station(rs.getInt(1), rs.getInt(2), rs.getString(3)), topic);
    }

    /**
     * How many passages the chapters of each station quote.
     *
     * @param topic the subject's key
     * @return the station's place → its passages
     */
    public Map<Integer, Integer> quotedByStation(int topic) {
        return counts("select s.position, count(*) from topic_ayah y join topic_station s on s.pk_id = y.station_id "
                + "where y.topic_id = ? and y.kind = 'CHAPTER' group by s.position", topic);
    }

    /**
     * How many ayahs of each surah a tafsir names for a subject.
     *
     * @param topic the subject's key
     * @return the surahs, in the mushaf's order
     */
    public List<DtoTopicSurah> surahs(int topic) {
        return jdbc.query("select surah_id, sum(ayah_to - ayah_from + 1) from topic_ayah where topic_id = ? "
                + "and station_id is null and kind = 'TAFSIR' group by surah_id order by surah_id",
                (rs, n) -> new DtoTopicSurah(rs.getInt(1), rs.getInt(2)), topic);
    }

    /**
     * The passages that a station's chapters quote.
     *
     * @param topic   the subject's key
     * @param station the station's key
     * @return the passages, in the chapters' order
     */
    public List<Place> quoted(int topic, int station) {
        return places(PASSAGE + "and y.station_id = ? order by y.pk_id", topic, "CHAPTER", station);
    }

    /**
     * The passages that the tafsir names for a station, without those its chapters quote.
     *
     * @param topic   the subject's key
     * @param station the station's key
     * @return the passages, in the mushaf's order
     */
    public List<Place> explained(int topic, int station) {
        return places(PASSAGE + "and y.station_id = ? and not exists (select 1 from topic_ayah q "
                + "where q.station_id = y.station_id and q.kind = 'CHAPTER' and q.surah_id = y.surah_id and q.ayah_from <= y.ayah_from "
                + "and q.ayah_to >= y.ayah_to) order by y.surah_id, y.ayah_from", topic, "TAFSIR", station);
    }

    /**
     * How many passages the tafsir names for a subject, outside its stations.
     *
     * @param topic the subject's key
     * @param surah one surah, or {@code null} for all
     * @return their number
     */
    public int countExplained(int topic, Integer surah) {
        return jdbc.queryForObject("select count(*) from topic_ayah y where y.topic_id = ? and y.kind = 'TAFSIR' " + EXPLAINED,
                Integer.class, topic, surah, surah);
    }

    /**
     * One page of the passages the tafsir names for a subject, outside its stations.
     *
     * @param topic the subject's key
     * @param surah one surah, or {@code null} for all
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the passages, in the mushaf's order
     */
    public List<Place> explained(int topic, Integer surah, int page, int size) {
        return places(PASSAGE + EXPLAINED + "order by y.surah_id, y.ayah_from limit ? offset ?", topic, "TAFSIR", surah, surah, size,
                (long) page * size);
    }

    /**
     * The chapters of hadith of a station.
     *
     * @param station the station's key
     * @return the chapters, in order
     */
    public List<HadithChapter> hadithChapters(int station) {
        return jdbc.query("select coalesce(sunnah_chapter_id, hadith_chapter_id), hadith_chapter_id is not null from topic_station_chapter "
                + "where station_id = ? and num_nonnulls(sunnah_chapter_id, hadith_chapter_id) = 1 order by position",
                (rs, n) -> new HadithChapter(rs.getInt(1), rs.getBoolean(2)), station);
    }

    /**
     * The chapters of the scholars' books of a station, each with its first words when some of its texts are meant.
     *
     * @param station the station's key
     * @return the chapters, in order
     */
    public List<DtoTopicScholarPlace> scholarChapters(int station) {
        return jdbc.query("select b.code, b.title, b.author, d.position, d.title, c.item_from, c.item_to, "
                + "i.text from topic_station_chapter c join book_chapter d on d.pk_id = c.book_chapter_id join book b on b.pk_id = d.book_id "
                + "left join book_item i on i.chapter_id = d.pk_id and i.position = c.item_from where c.station_id = ? order by c.position",
                (rs, n) -> new DtoTopicScholarPlace(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getString(5),
                        rs.getObject(6, Integer.class), rs.getObject(7, Integer.class),
                        rs.getString(8) == null ? null : OpeningWords.of(rs.getString(8))), station);
    }

    /**
     * The stations of some subjects.
     *
     * @param topics the subjects' keys, one at least
     * @return subject → its stations
     */
    public Map<Integer, Integer> countStations(List<Integer> topics) {
        return counts("select topic_id, count(*) from topic_station where topic_id" + in(topics) + "group by topic_id");
    }

    /**
     * The hadiths in the chapters of some subjects.
     *
     * @param topics the subjects' keys, one at least
     * @return subject → its hadiths
     */
    public Map<Integer, Integer> countHadiths(List<Integer> topics) {
        return counts(HADITHS + in(topics) + "group by s.topic_id");
    }

    /**
     * The passages quoted in the chapters of some subjects, each once.
     *
     * @param topics the subjects' keys, one at least
     * @return subject → its passages
     */
    public Map<Integer, Integer> countQuoted(List<Integer> topics) {
        return counts("select topic_id, count(distinct (surah_id, ayah_from, ayah_to)) from topic_ayah "
                + "where kind = 'CHAPTER' and station_id is not null and topic_id" + in(topics) + "group by topic_id");
    }

    /**
     * The passage each of some subjects opens with.
     *
     * @param topics the subjects' keys, one at least
     * @return subject → its passage; a subject without one is absent
     */
    public Map<Integer, Place> openings(List<Integer> topics) {
        Map<Integer, Place> openings = new HashMap<>();
        jdbc.query("select topic_id, surah_id, ayah_from, ayah_to from topic_ayah where kind = 'CHAPTER' and station_id is null "
                + "and topic_id" + in(topics) + "order by pk_id", rs -> {
                    openings.putIfAbsent(rs.getInt(1), new Place(rs.getInt(2), rs.getInt(3), rs.getInt(4)));
                });
        return openings;
    }

    /**
     * The subjects linked to a subject or to one of its stations.
     *
     * @param topic   the subject's key
     * @param station the station's key, or 0 for the whole subject
     * @return their codes, in order
     */
    public List<String> linked(int topic, int station) {
        return jdbc.queryForList("select x.code from topic_link l join topic x on x.pk_id = l.linked_topic_id where l.topic_id = ? "
                + "and coalesce(l.station_id, 0) = ? order by l.position", String.class, topic, station);
    }

    /**
     * The book whose explanations name a subject.
     *
     * @param topic the subject's key
     * @return its Arabic name, or nothing when it was not fetched yet
     */
    public Optional<String> tafsirName(int topic) {
        return jdbc.queryForList("select f.name_ar from tafsir f where f.pk_id = (select max(tafsir_id) from topic_ayah "
                + "where topic_id = ?)", String.class, topic).stream().findFirst();
    }

    /**
     * Subjects shown.
     *
     * @param rest the rest of the question: a condition, an order
     * @param args its values
     * @return the subjects
     */
    private List<Topic> topics(String rest, Object... args) {
        return jdbc.query("select t.pk_id, t.code, t.name_ar, g.code, g.name_ar from topic t join topic_group g "
                + "on g.pk_id = t.group_id where " + SHOWN + " " + rest, (rs, n) -> new Topic(rs.getInt(1), rs.getString(2),
                rs.getString(3), rs.getString(4), rs.getString(5)), args);
    }

    /**
     * Passages by their places.
     *
     * @param sql  the question, with {@link #PASSAGE}
     * @param args its values
     * @return the places
     */
    private List<Place> places(String sql, Object... args) {
        return jdbc.query(sql, (rs, n) -> new Place(rs.getInt(1), rs.getInt(3), rs.getInt(4)), args);
    }

    /**
     * Counts by key.
     *
     * @param sql  a question of two columns: a key, and its count
     * @param args its values
     * @return key → count; a key with nothing to count is absent
     */
    private Map<Integer, Integer> counts(String sql, Object... args) {
        Map<Integer, Integer> counts = new HashMap<>();
        jdbc.query(sql, rs -> {
            counts.put(rs.getInt(1), rs.getInt(2));
        }, args);
        return counts;
    }

    /**
     * A condition on some keys.
     *
     * @param keys the keys
     * @return the condition, with a space at each end
     */
    private static String in(List<Integer> keys) {
        return " in (" + String.join(",", keys.stream().map(String::valueOf).toList()) + ") ";
    }

    /**
     * A subject's row.
     *
     * @param id        its key
     * @param code      its code
     * @param name      its Arabic name
     * @param group     its group's code
     * @param groupName the group's Arabic name
     */
    public record Topic(int id, String code, String name, String group, String groupName) {
    }

    /**
     * A station's row.
     *
     * @param id       its key
     * @param position its place, from 1
     * @param title    its title
     */
    public record Station(int id, int position, String title) {
    }

    /**
     * A chapter's book.
     *
     * @param station the station's place
     * @param order   the book's order among the books
     * @param book    the book, with the chapter's hadiths
     */
    public record InBook(int station, int order, DtoTopicBook book) {
    }

    /**
     * A passage of the Quran.
     *
     * @param surah the surah
     * @param from  the first ayah
     * @param to    the last ayah
     */
    public record Place(int surah, int from, int to) {
    }

    /**
     * A chapter of hadith.
     *
     * @param id  its key
     * @param own whether its book is not sunnah.com's
     */
    public record HadithChapter(int id, boolean own) {
    }
}
