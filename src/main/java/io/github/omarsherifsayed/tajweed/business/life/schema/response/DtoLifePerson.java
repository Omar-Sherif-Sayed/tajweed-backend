package io.github.omarsherifsayed.tajweed.business.life.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A man of the tree of teachers.
 *
 * @param key    his part and his code: {@code scholars/nafi}, which is also the end of his page's address
 * @param nameAr his Arabic name
 * @param diedAh the Hijri year of his death, or {@code null}
 */
@Schema(description = "A man of the tree of teachers.")
public record DtoLifePerson(String key, String nameAr, Integer diedAh) {
}
