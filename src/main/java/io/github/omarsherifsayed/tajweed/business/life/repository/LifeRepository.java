package io.github.omarsherifsayed.tajweed.business.life.repository;

import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeBook;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeDate;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeGroup;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePerson;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePlace;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeTeacher;
import io.github.omarsherifsayed.tajweed.business.life.service.LifePart;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicScholarChapter;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicSurah;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Reads the Lives ({@code life*}): the parts, the lives of each with what is known of them, and the chapters they lead to.
 */
@Repository
@RequiredArgsConstructor
public class LifeRepository {

    /** The columns of a scholar's chapter by its title. */
    private static final String TITLE = "select b.code, b.title, b.author, d.position, d.title from book_chapter d "
            + "join book b on b.pk_id = d.book_id ";

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The groups of a part.
     *
     * @param part the part
     * @return the groups, in order
     */
    public List<DtoLifeGroup> groups(LifePart part) {
        return jdbc.query("select code, name_ar, chapter_from, chapter_to from life_group where part = ? order by position",
                (rs, n) -> new DtoLifeGroup(rs.getString(1), rs.getString(2), rs.getObject(3, Integer.class), rs.getObject(4, Integer.class)),
                part.name());
    }

    /**
     * The lives of a part, in order.
     *
     * @param part the part
     * @return the lives shown
     */
    public List<Life> lives(LifePart part) {
        return jdbc.query("select pk_id, code, name_ar, died_ah from life where part = ? and status = 'REVIEWED' order by position",
                (rs, n) -> new Life(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getObject(4, Integer.class)), part.name());
    }

    /**
     * The groups each life of a part is in.
     *
     * @param part the part
     * @return life → the codes of its groups, in order
     */
    public Map<Integer, List<String>> groupsOfLives(LifePart part) {
        return grouped("select x.life_id, g.code from life_group_member x join life_group g on g.pk_id = x.group_id "
                + of(part) + "order by g.position", (rs, n) -> rs.getString(2));
    }

    /**
     * How many scholars' chapters and hadiths each life of a part has.
     *
     * @param part the part
     * @return life → its numbers, one of each
     */
    public Map<Integer, List<Count>> counts(LifePart part) {
        return grouped("select x.life_id, count(x.book_chapter_id), "
                + "coalesce(sum((select count(*) from sunnah_hadith h where h.chapter_id = x.sunnah_chapter_id) "
                + "+ (select count(*) from hadith_item i where i.chapter_id = x.hadith_chapter_id)), 0) from life_chapter x " + of(part)
                + "group by x.life_id", (rs, n) -> new Count(rs.getInt(2), rs.getInt(3)));
    }

    /**
     * How many times each surah names the lives of a part.
     *
     * @param part the part
     * @return life → its surahs, in the mushaf's order
     */
    public Map<Integer, List<DtoTopicSurah>> surahs(LifePart part) {
        return grouped("select x.life_id, x.surah_id, sum(x.times) from life_ayah x " + of(part)
                + "group by x.life_id, x.surah_id order by x.surah_id", (rs, n) -> new DtoTopicSurah(rs.getInt(2), rs.getInt(3)));
    }

    /**
     * The dates the books give for the lives of a part.
     *
     * @param part the part
     * @return life → its dates, in the chapters' order
     */
    public Map<Integer, List<DtoLifeDate>> dates(LifePart part) {
        return grouped("select x.life_id, b.code, b.author, x.date_words from life_chapter x "
                + "join book_chapter d on d.pk_id = x.book_chapter_id join book b on b.pk_id = d.book_id " + of(part)
                + "and x.date_words is not null order by x.position",
                (rs, n) -> new DtoLifeDate(rs.getString(2), rs.getString(3), rs.getString(4)));
    }

    /**
     * The books of a part's lives: a scholar's own, or those the chapters are of.
     *
     * @param part the part
     * @return life → its books, in their order
     */
    public Map<Integer, List<DtoLifeBook>> books(LifePart part) {
        String titleAr = "(select t.title from sunnah_collection_text t where t.collection_id = s.pk_id and t.language = 'ar')";
        String kind = "case when s.pk_id is not null or k.pk_id is not null then 'COLLECTION' when d.pk_id is not null then 'BOOK' else 'TAFSIR' end";
        String code = "coalesce(s.name, replace(lower(k.code), '_', '-'), d.code, t.pk_id::text)";
        String title = "coalesce(" + titleAr + ", k.title, d.title, t.name_ar)";
        String from = part == LifePart.SCHOLAR
                ? " from life_book x left join sunnah_collection s on s.pk_id = x.sunnah_collection_id "
                + "left join hadith_book k on k.pk_id = x.hadith_book_id left join book d on d.pk_id = x.book_id "
                + "left join tafsir t on t.pk_id = x.tafsir_id "
                : " from life_chapter x left join sunnah_chapter sc on sc.pk_id = x.sunnah_chapter_id "
                + "left join sunnah_book sb on sb.pk_id = sc.book_id left join sunnah_collection s on s.pk_id = sb.collection_id "
                + "left join hadith_chapter hc on hc.pk_id = x.hadith_chapter_id left join hadith_section hs on hs.pk_id = hc.section_id "
                + "left join hadith_book k on k.pk_id = hs.book_id left join book_chapter dc on dc.pk_id = x.book_chapter_id "
                + "left join book d on d.pk_id = dc.book_id left join tafsir t on false ";
        return grouped("select x.life_id, " + kind + ", " + code + ", min(" + title + ")" + from + of(part) + "group by 1, 2, 3 order by min(x.position)",
                (rs, n) -> new DtoLifeBook(rs.getString(2), rs.getString(3), rs.getString(4).replaceAll("\\p{Cf}", "").strip()));
    }

    /**
     * The hadiths the groups of a part open with.
     *
     * @param part the part
     * @return group and hadith, in order
     */
    public List<GroupHadith> groupHadiths(LifePart part) {
        return jdbc.query("select g.code, h.sunnah_hadith_id from life_group_hadith h join life_group g on g.pk_id = h.group_id "
                + "where g.part = ? order by g.position, h.position", (rs, n) -> new GroupHadith(rs.getString(1), rs.getInt(2)), part.name());
    }

    /**
     * The chapters of a book by their titles.
     *
     * @param book the book's code
     * @return the chapters, in the book's order
     */
    public List<DtoTopicScholarChapter> titles(String book) {
        return titles("where b.code = ?", book);
    }

    /**
     * The chapters of a book that are in no life of the prophets.
     *
     * @param book the book's code
     * @return the chapters, in the book's order
     */
    public List<DtoTopicScholarChapter> titlesInNoProphet(String book) {
        return titles("where b.code = ? and not exists (select 1 from life_chapter c join life l on l.pk_id = c.life_id "
                + "where c.book_chapter_id = d.pk_id and l.part = 'PROPHET')", book);
    }

    /**
     * The ayahs that name a life.
     *
     * @param life its key
     * @return the ayahs, in the mushaf's order
     */
    public List<AyahPlace> ayahs(int life) {
        return jdbc.query("select surah_id, ayah from life_ayah where life_id = ? order by surah_id, ayah",
                (rs, n) -> new AyahPlace(rs.getInt(1), rs.getInt(2)), life);
    }

    /**
     * The chapters of hadith of a life.
     *
     * @param life its key
     * @return the chapters, in order
     */
    public List<HadithChapter> hadithChapters(int life) {
        return jdbc.query("select coalesce(sunnah_chapter_id, hadith_chapter_id), hadith_chapter_id is not null from life_chapter "
                + "where life_id = ? and book_chapter_id is null order by position",
                (rs, n) -> new HadithChapter(rs.getInt(1), rs.getBoolean(2)), life);
    }

    /**
     * The scholars' chapters of a life, each with its whole text.
     *
     * @param life its key
     * @return the chapters, in order
     */
    public List<ScholarChapter> scholarChapters(int life) {
        return jdbc.query("select b.code, b.title, b.author, d.position, d.title, coalesce(d.text || ' ', '') "
                + "|| coalesce((select string_agg(i.text, ' ' order by i.position) from book_item i where i.chapter_id = d.pk_id), '') "
                + "from life_chapter c join book_chapter d on d.pk_id = c.book_chapter_id join book b on b.pk_id = d.book_id "
                + "where c.life_id = ? order by c.position", (rs, n) -> new ScholarChapter(rs.getString(1), rs.getString(2),
                rs.getString(3), rs.getInt(4), rs.getString(5), rs.getString(6)), life);
    }

    /**
     * The places of the Quran that the first scholar's book quotes in a life's chapters.
     *
     * @param life its key
     * @return the places, in the mushaf's order; some may touch or repeat
     */
    public List<DtoLifePlace> quoted(int life) {
        return jdbc.query("select q.surah_id, u.name_ar, q.ayah_from, q.ayah_to from book_quran_passage q "
                + "left join book_item i on i.pk_id = q.item_id join book_chapter d on d.pk_id = coalesce(q.chapter_id, i.chapter_id) "
                + "join surah u on u.pk_id = q.surah_id where d.pk_id in (select book_chapter_id from life_chapter where life_id = ?) "
                + "and d.book_id = (select f.book_id from life_chapter c join book_chapter f on f.pk_id = c.book_chapter_id "
                + "where c.life_id = ? order by c.position limit 1) order by q.surah_id, q.ayah_from, q.ayah_to desc",
                (rs, n) -> new DtoLifePlace(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getInt(4)), life, life);
    }

    /**
     * The kinships the Quran states between lives of a part.
     *
     * @param part the part
     * @param code one life, on either side, or {@code null} for all
     * @return the kinships, in the order of the list
     */
    public List<Kinship> kinships(LifePart part, String code) {
        return jdbc.query("select a.code, a.name_ar, b.code, b.name_ar, k.kind, k.surah_id, k.ayah from life_link k "
                + "join life a on a.pk_id = k.life_id join life b on b.pk_id = k.linked_life_id where a.part = ? "
                + "and a.status = 'REVIEWED' and b.status = 'REVIEWED' and (?::text is null or ?::text in (a.code, b.code)) order by k.pk_id",
                (rs, n) -> new Kinship(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                        new AyahPlace(rs.getInt(6), rs.getInt(7))), part.name(), code, code);
    }

    /**
     * The links between students and their teachers.
     *
     * @param life one life, on either side, or {@code null} for all
     * @return the links, by the years the books' authors died
     */
    public List<DtoLifeTeacher> teachers(Integer life) {
        return jdbc.query("select s.part, s.code, t.part, t.code, k.manner, b.title, b.author, c.title, k.quote from life_teacher k "
                + "join life s on s.pk_id = k.student_id join life t on t.pk_id = k.teacher_id join book b on b.pk_id = k.book_id "
                + "join book_chapter c on c.book_id = b.pk_id and c.position = k.chapter where s.status = 'REVIEWED' and t.status = 'REVIEWED' "
                + "and (?::int is null or ?::int in (k.student_id, k.teacher_id)) order by k.pk_id",
                (rs, n) -> new DtoLifeTeacher(key(rs.getString(1), rs.getString(2)), key(rs.getString(3), rs.getString(4)), rs.getString(5),
                        rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9)), life, life);
    }

    /**
     * The men of the tree of teachers: everyone who is in a link.
     *
     * @return the men, by part, then in the order of the lives
     */
    public List<DtoLifePerson> people() {
        return jdbc.query("select part, code, name_ar, died_ah from life where status = 'REVIEWED' and pk_id in "
                + "(select student_id from life_teacher union select teacher_id from life_teacher) order by part, position",
                (rs, n) -> new DtoLifePerson(key(rs.getString(1), rs.getString(2)), rs.getString(3), rs.getObject(4, Integer.class)));
    }

    /**
     * A life's key in an answer, as its address ends.
     *
     * @param part its part in the table
     * @param code its code
     * @return e.g. {@code scholars/nafi}
     */
    private static String key(String part, String code) {
        return LifePart.valueOf(part).getPath() + "/" + code;
    }

    /**
     * The lives of a part, for the rows {@code x} that belong to one.
     *
     * @param part the part
     * @return the join and the condition, with a space at the end
     */
    private static String of(LifePart part) {
        return "join life l on l.pk_id = x.life_id where l.part = '" + part.name() + "' and l.status = 'REVIEWED' ";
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
     * Rows by the life they are of.
     *
     * @param sql the query; its first column is the life
     * @param row reads a row
     * @param <T> what a row is read as
     * @return life → its rows, in the query's order
     */
    private <T> Map<Integer, List<T>> grouped(String sql, RowMapper<T> row) {
        Map<Integer, List<T>> lives = new LinkedHashMap<>();
        jdbc.query(sql, rs -> {
            lives.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(row.mapRow(rs, rs.getRow()));
        });
        return lives;
    }

    /**
     * A life's row.
     *
     * @param id     its key
     * @param code   its code
     * @param nameAr its Arabic name
     * @param diedAh the year of the death, or {@code null}
     */
    public record Life(int id, String code, String nameAr, Integer diedAh) {
    }

    /**
     * What a life has.
     *
     * @param chapters the scholars' chapters
     * @param hadiths  the hadiths
     */
    public record Count(int chapters, int hadiths) {
    }

    /**
     * A hadith of a group.
     *
     * @param group  the group's code
     * @param hadith the hadith's row
     */
    public record GroupHadith(String group, int hadith) {
    }

    /**
     * An ayah.
     *
     * @param surah the surah
     * @param ayah  its number there
     */
    public record AyahPlace(int surah, int ayah) {
    }

    /**
     * A chapter of hadith.
     *
     * @param id  its key
     * @param own whether its book is not sunnah.com's
     */
    public record HadithChapter(int id, boolean own) {
    }

    /**
     * A scholar's chapter.
     *
     * @param book   its book's code
     * @param title  its book's title
     * @param author its book's author
     * @param number its place in the book
     * @param name   its title
     * @param text   its whole text
     */
    public record ScholarChapter(String book, String title, String author, int number, String name, String text) {
    }

    /**
     * A kinship.
     *
     * @param code       one life
     * @param name       its Arabic name
     * @param linkedCode the other
     * @param linkedName its Arabic name
     * @param kind       what they are to each other
     * @param ayah       the ayah that says so
     */
    public record Kinship(String code, String name, String linkedCode, String linkedName, String kind, AyahPlace ayah) {
    }
}
