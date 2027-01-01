package io.github.omarsherifsayed.tajweed.business.hadith.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCommentary;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanation;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanationPassage;
import io.github.omarsherifsayed.tajweed.business.hadith.search.HadithExplanationIndex;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Reads what the books say of a hadith of sunnah.com's collections: HadeethEnc's short explanation, and the commentaries of
 * V1_10_0. Every text is passed on exactly as stored, each book apart.
 */
@Component
@RequiredArgsConstructor
class HadithExplanationReader {

    /** HadeethEnc's code among the books. */
    private static final String HADEETHENC = "HADEETHENC";

    /** The database. */
    private final JdbcTemplate jdbc;

    /** The hadiths HadeethEnc explains. */
    private final HadithExplanationIndex index;

    /**
     * The commentaries.
     *
     * @return them, by the years their authors died
     */
    List<DtoHadithCommentary> commentaries() {
        return jdbc.query("select c.code, c.title, c.author, c.author_died, s.name, coalesce(n.hadiths, 0) "
                + "from hadith_commentary c join sunnah_collection s on s.pk_id = c.collection_id left join (select commentary_id, "
                + "count(*) hadiths from (select distinct p.commentary_id, l.hadith_id from hadith_commentary_link l "
                + "join hadith_commentary_passage p on p.pk_id = l.passage_id) explained group by commentary_id) n "
                + "on n.commentary_id = c.pk_id order by c.author_died, c.pk_id",
                (rs, n) -> new DtoHadithCommentary(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getString(5),
                        rs.getInt(6)));
    }

    /**
     * Which of some hadiths have an explanation.
     *
     * @param rows their rows
     * @return the rows of those that have one
     */
    Set<Integer> explained(List<Integer> rows) {
        Set<Integer> found = new HashSet<>();
        if (!rows.isEmpty()) {
            found.addAll(jdbc.queryForList("select distinct hadith_id from hadith_commentary_link where hadith_id in ("
                    + String.join(",", rows.stream().map(String::valueOf).toList()) + ")", Integer.class));
            rows.stream().filter(r -> !index.of(r).isEmpty()).forEach(found::add);
        }
        return found;
    }

    /**
     * The explanations of a hadith.
     *
     * @param row      its row
     * @param language the request's language: HadeethEnc's explanation is in it when published, else in Arabic
     * @return HadeethEnc's first, then the commentaries by the years their authors died
     */
    List<DtoHadithExplanation> of(int row, String language) {
        List<DtoHadithExplanation> all = new ArrayList<>();
        for (int id : index.of(row)) {
            jdbc.query("select language, explanation from hadeethenc_hadith_text where hadith_id = ? and language in ('ar', ?) "
                    + "and explanation <> '' order by language = 'ar' limit 1", rs -> {
                        all.add(new DtoHadithExplanation(HADEETHENC, HadithMapper.HADEETHENC.name(), null, null, null, rs.getString(1),
                                HadithMapper.sourceUrl(id, rs.getString(1)),
                                List.of(new DtoHadithExplanationPassage(null, null, null, rs.getString(2)))));
                    }, id, language);
        }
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
                }, row);
        all.addAll(books.values());
        return all;
    }
}
