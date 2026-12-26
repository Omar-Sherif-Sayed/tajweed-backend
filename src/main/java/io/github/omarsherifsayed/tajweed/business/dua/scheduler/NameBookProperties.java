package io.github.omarsherifsayed.tajweed.business.dua.scheduler;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The settings of the books of the Names whose text is private, under {@code tajweed.name-books}.
 *
 * @param folder the folder of their files ({@code NAME_BOOKS_FOLDER}), or empty: nothing is read
 */
@Validated
@ConfigurationProperties(prefix = "tajweed.name-books")
public record NameBookProperties(@NotNull String folder) {
}
