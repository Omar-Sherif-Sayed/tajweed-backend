package io.github.omarsherifsayed.tajweed.business.hadith.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.repository.HadithExplanationRepository;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithCommentary;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanation;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithExplanationPassage;
import io.github.omarsherifsayed.tajweed.business.hadith.search.HadithExplanationIndex;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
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

    /** Reads the explanations. */
    private final HadithExplanationRepository repository;

    /** The hadiths HadeethEnc explains. */
    private final HadithExplanationIndex index;

    /**
     * The commentaries.
     *
     * @return them, by the years their authors died
     */
    List<DtoHadithCommentary> commentaries() {
        return repository.commentaries();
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
            found.addAll(repository.explained(rows));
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
            repository.hadeethEnc(id, language).ifPresent(e -> all.add(new DtoHadithExplanation(HADEETHENC,
                    HadithMapper.HADEETHENC.name(), null, null, null, e.language(), HadithMapper.sourceUrl(id, e.language()),
                    List.of(new DtoHadithExplanationPassage(null, null, null, e.text())))));
        }
        all.addAll(repository.ofCommentaries(row));
        return all;
    }
}
