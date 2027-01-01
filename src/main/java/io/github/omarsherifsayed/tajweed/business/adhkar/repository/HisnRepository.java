package io.github.omarsherifsayed.tajweed.business.adhkar.repository;

import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoAdhkarChapterSummary;
import io.github.omarsherifsayed.tajweed.business.adhkar.schema.response.DtoDhikrSunnah;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Reads the tables of V1_7_0: the parts of «حصن المسلم», its adhkar and the virtues it states.
 */
@Repository
@RequiredArgsConstructor
public class HisnRepository {

    /** The columns of a dhikr. */
    private static final String ITEMS = "select pk_id, chapter_id, number_in_chapter, page, text, repeat_count, "
            + "repeat_text, sunnah_hadith_number from hisn_item";

    /** A dhikr's row. */
    private static final RowMapper<Item> ITEM = (rs, n) -> new Item(rs.getInt(1), rs.getInt(2), rs.getObject(3, Integer.class),
            rs.getInt(4), rs.getString(5), rs.getObject(6, Integer.class), rs.getString(7), rs.getString(8));

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The parts, each with its number of adhkar.
     *
     * @return the parts, in order
     */
    public List<DtoAdhkarChapterSummary> chapterSummaries() {
        return jdbc.query("select c.pk_id, c.title, c.page, "
                + "(select count(*) from hisn_item i where i.chapter_id = c.pk_id) from hisn_chapter c order by c.pk_id",
                (rs, n) -> new DtoAdhkarChapterSummary(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getInt(4)));
    }

    /**
     * One part.
     *
     * @param number its number
     * @return the part, or nothing
     */
    public Optional<Chapter> chapter(int number) {
        return chapters().stream().filter(c -> c.number() == number).findFirst();
    }

    /**
     * The parts with their own texts.
     *
     * @return the parts, in order
     */
    public List<Chapter> chapters() {
        return jdbc.query("select pk_id, title, page, text from hisn_chapter order by pk_id",
                (rs, n) -> new Chapter(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getString(4)));
    }

    /**
     * The adhkar of a part.
     *
     * @param chapter the part's number
     * @return its adhkar, in order
     */
    public List<Item> items(int chapter) {
        return jdbc.query(ITEMS + " where chapter_id = ? order by pk_id", ITEM, chapter);
    }

    /**
     * Every dhikr.
     *
     * @return its key → the dhikr
     */
    public Map<Integer, Item> items() {
        Map<Integer, Item> items = new HashMap<>();
        jdbc.query(ITEMS, ITEM).forEach(i -> items.put(i.id(), i));
        return items;
    }

    /**
     * The virtues the book states.
     *
     * @return the virtues, in order
     */
    public List<Virtue> virtues() {
        return jdbc.query("select position, kind, item_id, footnote_id from hisn_virtue order by position",
                (rs, n) -> new Virtue(rs.getInt(1), rs.getString(2), rs.getObject(3, Integer.class), rs.getObject(4, Integer.class)));
    }

    /**
     * sunnah.com's entries of some adhkar, as far as the sync has fetched them: the page and the English text.
     *
     * @param numbers the adhkar's numbers there
     * @return number → entry
     */
    public Map<String, DtoDhikrSunnah> sunnah(List<String> numbers) {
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
     * A part's row.
     *
     * @param number its number
     * @param title  its title
     * @param page   its page
     * @param text   its own text, or {@code null}
     */
    public record Chapter(int number, String title, int page, String text) {
    }

    /**
     * A dhikr's row.
     *
     * @param id           its key
     * @param chapter      its part
     * @param number       its number in the part, or {@code null}
     * @param page         its page
     * @param text         its text as stored
     * @param repeatCount  how many times it is said, or {@code null}
     * @param repeatText   the book's words of that count, or {@code null}
     * @param sunnahNumber its number on sunnah.com, or {@code null}
     */
    public record Item(int id, int chapter, Integer number, int page, String text, Integer repeatCount, String repeatText,
            String sunnahNumber) {
    }

    /**
     * A virtue's row.
     *
     * @param position its place among the virtues
     * @param kind     where the book states it
     * @param item     its dhikr, or {@code null}
     * @param footnote its footnote, or {@code null}
     */
    public record Virtue(int position, String kind, Integer item, Integer footnote) {
    }
}
