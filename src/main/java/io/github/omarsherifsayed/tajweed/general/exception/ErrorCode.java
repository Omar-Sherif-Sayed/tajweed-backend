package io.github.omarsherifsayed.tajweed.general.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Every error the API can answer with — one list for the whole backend, grouped by prefix ({@code AGENTS.md} §9).
 *
 * <p>Each code has its HTTP status and a message key; the key exists in all 22 message files
 * ({@code i18n/messages_*.properties}), which a test checks. The three clients show the message, or their own text
 * for the code. A code is never renamed once published: clients depend on the names.
 */
@Getter
public enum ErrorCode {

    /** The path does not exist (no endpoint answers it). */
    NOT_FOUND_PATH(HttpStatus.NOT_FOUND, "error.not_found_path"),

    /** The surah exists, but has no ayah with this number (for example 1:8 — Al-Fatihah has 7 ayahs). */
    NOT_FOUND_AYAH(HttpStatus.NOT_FOUND, "error.not_found_ayah"),

    /** No reciter has this id. */
    NOT_FOUND_RECITER(HttpStatus.NOT_FOUND, "error.not_found_reciter"),

    /** No recitation has this id. */
    NOT_FOUND_RECITATION(HttpStatus.NOT_FOUND, "error.not_found_recitation"),

    /** The recitation has no ayah timings for this surah (it has none at all, or not this surah). */
    NOT_FOUND_TIMINGS(HttpStatus.NOT_FOUND, "error.not_found_timings"),

    /** No radio station has this id. */
    NOT_FOUND_RADIO(HttpStatus.NOT_FOUND, "error.not_found_radio"),

    /** No hadith has this id (or it has not been fetched from HadeethEnc yet). */
    NOT_FOUND_HADITH(HttpStatus.NOT_FOUND, "error.not_found_hadith"),

    /** No hadith category has this id. */
    NOT_FOUND_HADITH_CATEGORY(HttpStatus.NOT_FOUND, "error.not_found_hadith_category"),

    /** No hadith collection of sunnah.com has this name (or it has not been fetched yet). */
    NOT_FOUND_HADITH_COLLECTION(HttpStatus.NOT_FOUND, "error.not_found_hadith_collection"),

    /** The hadith collection has no book with this number. */
    NOT_FOUND_HADITH_BOOK(HttpStatus.NOT_FOUND, "error.not_found_hadith_book"),

    /** Hisn al-Muslim has no part with this number (-1 the preface, 0 «فضل الذكر», 1 – 132 its chapters). */
    NOT_FOUND_ADHKAR_CHAPTER(HttpStatus.NOT_FOUND, "error.not_found_adhkar_chapter"),

    /** The books of duas and ruqyah have no such book or chapter. */
    NOT_FOUND_BOOK_CHAPTER(HttpStatus.NOT_FOUND, "error.not_found_book_chapter"),

    /** No subject has this code, or it has no station with this place. */
    NOT_FOUND_TOPIC(HttpStatus.NOT_FOUND, "error.not_found_topic"),

    /** The Lives have no such part, or it holds no life with this code. */
    NOT_FOUND_LIFE(HttpStatus.NOT_FOUND, "error.not_found_life"),

    /** No tafsir has this id. */
    NOT_FOUND_TAFSIR(HttpStatus.NOT_FOUND, "error.not_found_tafsir"),

    /** No book of the dictionary has this entry. */
    NOT_FOUND_DICTIONARY_ENTRY(HttpStatus.NOT_FOUND, "error.not_found_dictionary_entry"),

    /** The request is malformed: a missing or invalid parameter, a body that cannot be read. */
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "error.invalid_request"),

    /** The mosques' square is not written as {@code latIndex:lonIndex} within the world (F46). */
    INVALID_MOSQUE_CELL(HttpStatus.BAD_REQUEST, "error.invalid_mosque_cell"),

    /** OpenStreetMap could not be asked for a square never kept before (F46). */
    UNAVAILABLE_MOSQUES(HttpStatus.SERVICE_UNAVAILABLE, "error.unavailable_mosques"),

    /** The path exists, but not with this HTTP method (the API is read-only: almost everything is GET). */
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "error.method_not_allowed"),

    /** The client sent too many requests in a minute (see {@code tajweed.rate-limit}). */
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "error.rate_limited"),

    /** An unexpected failure on our side; the details are in the server log, never in the answer. */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "error.internal_error");

    /** The HTTP status the answer carries. */
    private final HttpStatus status;

    /** The key of the message in the {@code i18n/messages_*.properties} files. */
    private final String messageKey;

    /**
     * Declares an error code.
     *
     * @param status     the HTTP status of the answer
     * @param messageKey the key of its message in the message files
     */
    ErrorCode(HttpStatus status, String messageKey) {
        this.status = status;
        this.messageKey = messageKey;
    }
}
