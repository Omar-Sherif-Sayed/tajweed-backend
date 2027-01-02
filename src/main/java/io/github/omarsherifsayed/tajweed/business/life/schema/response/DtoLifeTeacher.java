package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A link between a student and his teacher, with the sentence that states it.
 *
 * @param student the student's key
 * @param teacher the teacher's key
 * @param manner  {@code STUDIED}: he read with him or took from him; {@code NARRATED}: he narrated from him
 * @param title   the book's title
 * @param author  the book's author
 * @param chapter the title of the chapter there
 * @param quote   the book's words
 */
@Schema(description = "A student and his teacher, with the book's sentence that says so.")
public record DtoLifeTeacher(String student, String teacher, String manner, String title, String author, String chapter, String quote) {
}
