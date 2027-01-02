package io.github.omarsherifsayed.tajweed.business.life.service;

import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLife;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePartNames;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePartPage;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePassage;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeTeachers;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLives;
import java.util.List;

/**
 * Reads the Lives and the texts they point to.
 */
public interface LifeRetrievalService {

    /**
     * Every life, by its part.
     *
     * @return the parts
     */
    DtoLives getLives();

    /**
     * Every life, by its name alone.
     *
     * @return the parts, with the names of their lives
     */
    List<DtoLifePartNames> getNames();

    /**
     * A part with what its page shows.
     *
     * @param part its name in the address
     * @return the part
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_LIFE}
     */
    DtoLifePartPage getPart(String part);

    /**
     * A life, whole.
     *
     * @param part its part's name in the address
     * @param code its code
     * @return the life
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_LIFE}
     */
    DtoLife getLife(String part, String code);

    /**
     * Who learnt from whom, all of it or the links of one life, each with the sentence of the book that says so.
     *
     * @param part its part's name in the address, or {@code null} for everyone
     * @param code its code, or {@code null}
     * @return the men and the links
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_LIFE}
     */
    DtoLifeTeachers getTeachers(String part, String code);

    /**
     * A place of the Quran a life names, with its text and its explanation.
     *
     * @param surah the surah
     * @param from  the first ayah
     * @param to    the last ayah
     * @return the passage
     * @throws io.github.omarsherifsayed.tajweed.general.exception.BaseException {@code NOT_FOUND_AYAH}
     */
    DtoLifePassage getPassage(int surah, int from, int to);
}
