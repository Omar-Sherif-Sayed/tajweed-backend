package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A group of a part.
 *
 * @param code        its code, unique in the part
 * @param nameAr      its Arabic name
 * @param chapterFrom its first chapter of Ibn Hisham, or {@code null}
 * @param chapterTo   its last chapter there, or {@code null}
 */
@Schema(description = "A group of a part.")
public record DtoLifeGroup(String code, String nameAr, Integer chapterFrom, Integer chapterTo) {
}
