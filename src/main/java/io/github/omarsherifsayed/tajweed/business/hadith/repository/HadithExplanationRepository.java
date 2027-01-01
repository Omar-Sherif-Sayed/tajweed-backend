package io.github.omarsherifsayed.tajweed.business.hadith.repository;

import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCommentary;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanation;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanationPassage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads what the scholars' commentaries ({@code hadith_commentary*}) and HadeethEnc say of a hadith.
 */
@Repository
@RequiredArgsConstructor
public class HadithExplanationRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * The commentaries, each with the hadiths it explains.
     *
     * @return them, by the years their authors died
     */
    public List<DtoHadithCommentary> commentaries() {
        return jdbc.query("select c.code, c.title, c.author, c.author_died, s.name, coalesce(n.hadiths, 0) "
                + "from hadith_commentary c join sunnah_collection s on s.pk_id = c.collection_id left join (select commentary_id, "
                + "count(*) hadiths from (select distinct p.commentary_id, l.hadith_id from hadith_commentary_link l "
                + "join hadith_commentary_passage p on p.pk_id = l.passage_id) explained group by commentary_id) n "
                + "on n.commentary_id = c.pk_id order by c.author_died, c.pk_id",
                (rs, n) -> new DtoHadithCommentary(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getString(5),
                        rs.getInt(6)));
    }

    /**
     * Which of some hadiths a commentary explains.
     *
     * @param hadiths their rows, one at least
     * @return the rows of those that are explained
     */
    public List<Integer> explained(List<Integer> hadiths) {
        return jdbc.queryForList("select distinct hadith_id from hadith_commentary_link where hadith_id in ("
                + String.join(",", hadiths.stream().map(String::valueOf).toList()) + ")", Integer.class);
    }

    /**
     * HadeethEnc's explanation of one of its hadiths.
     *
     * @param id       the hadith's number there
     * @param language the language asked for; Arabic when it is not published in it
     * @return the explanation, or nothing
     */
    public Optional<Short> hadeethEnc(int id, String language) {
        return jdbc.query("select language, explanation from hadeethenc_hadith_text where hadith_id = ? and language in ('ar', ?) "
                + "and explanation <> '' order by language = 'ar' limit 1", (rs, n) -> new Short(rs.getString(1), rs.getString(2)),
                id, language).stream().findFirst();
    }

    /**
     * What the commentaries say of a hadith.
     *
     * @param hadith its row
     * @return one explanation for each book, by the years their authors died
     */
    public List<DtoHadithExplanation> ofCommentaries(int hadith) {
        Map<String, DtoHadithExplanation> books = new LinkedHashMap<>();
        jdbc.query("select c.code, c.title, c.author, c.author_died, c.edition, c.source_url, p.number_in_book, p.volume, p.page, "
                + "p.text from hadith_commentary_link l join hadith_commentary_passage p on p.pk_id = l.passage_id "
                + "join hadith_commentary c on c.pk_id = p.commentary_id where l.hadith_id = ? "
                + "order by c.author_died, c.pk_id, p.number_in_book is null, p.position", rs -> {
                    DtoHadithExplanation book = books.get(rs.getString(1));
                    if (book == null) {
                        book = new DtoHadithExplanation(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                                rs.getString(5), "ar", rs.getString(6), new ArrayList<>());
                        books.put(book.code(), book);
                    }
                    book.passages().add(new DtoHadithExplanationPassage((Integer) rs.getObject(7), rs.getInt(8), rs.getInt(9),
                            rs.getString(10)));
                }, hadith);
        return List.copyOf(books.values());
    }

    /**
     * A short explanation.
     *
     * @param language its language
     * @param text     the explanation as received
     */
    public record Short(String language, String text) {
    }
}
