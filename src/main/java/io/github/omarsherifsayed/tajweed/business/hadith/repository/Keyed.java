package io.github.omarsherifsayed.tajweed.business.hadith.repository;

/**
 * A row's response object with the row's key.
 *
 * @param id    the key
 * @param value the response object
 * @param <T>   its type
 */
public record Keyed<T>(int id, T value) {
}
