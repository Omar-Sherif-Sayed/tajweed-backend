package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The settings of the import of the words' roots, under {@code tajweed.word-roots}.
 *
 * @param importOnStart read the roots once the application has started ({@code WORD_ROOTS_IMPORT_ON_START}); roots
 *                      already whole in the database are not read again
 * @param url           where the file is ({@code WORD_ROOTS_URL}); any copy serves, as its checksum is fixed
 * @param timeout       how long the file may take
 */
@Validated
@ConfigurationProperties(prefix = "tajweed.word-roots")
public record WordRootProperties(boolean importOnStart, @NotBlank String url, @NotNull Duration timeout) {
}
