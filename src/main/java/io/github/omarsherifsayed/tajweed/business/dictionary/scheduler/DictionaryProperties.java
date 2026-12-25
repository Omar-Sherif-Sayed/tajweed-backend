package io.github.omarsherifsayed.tajweed.business.dictionary.scheduler;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The settings of the dictionary's import, under {@code tajweed.dictionary}.
 *
 * @param importOnStart read the books once the application has started ({@code DICTIONARY_IMPORT_ON_START}); a book
 *                      already whole in the database is not read again
 * @param baseUrl       where the files are ({@code https://raw.githubusercontent.com/samt-qa/khizanat-almaajim})
 * @param timeout       how long one file may take
 */
@Validated
@ConfigurationProperties(prefix = "tajweed.dictionary")
public record DictionaryProperties(boolean importOnStart, @NotBlank String baseUrl, @NotNull Duration timeout) {
}
