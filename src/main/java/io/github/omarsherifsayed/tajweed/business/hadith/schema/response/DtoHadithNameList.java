package io.github.omarsherifsayed.tajweed.business.hadith.schema.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The Names of Allah as one hadith lists them.
 *
 * @param source the hadith, whole, with its place, its grades and what the book says of it
 * @param names  the Names, as the book writes them and in its order
 * @param alsoIn the same narration in another book, with that book's grade
 */
@Schema(description = "The Names of Allah as one hadith lists them.")
public record DtoHadithNameList(DtoHadithSearchHit source, List<String> names, List<DtoHadithSearchHit> alsoIn) {
}
