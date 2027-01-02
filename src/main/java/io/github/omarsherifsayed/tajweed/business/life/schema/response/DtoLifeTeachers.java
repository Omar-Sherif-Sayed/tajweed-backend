package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Who learnt from whom.
 *
 * @param people the men, in the order of the lives
 * @param links  the links between them, by the years their books' authors died
 */
@Schema(description = "Who learnt from whom among the lives: the men and the links between them.")
public record DtoLifeTeachers(List<DtoLifePerson> people, List<DtoLifeTeacher> links) {
}
