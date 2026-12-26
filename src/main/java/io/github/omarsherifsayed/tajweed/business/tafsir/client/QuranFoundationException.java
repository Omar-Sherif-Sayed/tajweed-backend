package io.github.omarsherifsayed.tajweed.business.tafsir.client;

import java.util.List;
import lombok.Getter;

/**
 * An answer of the Quran Foundation's API that is not {@code 200}, or a request that could not be sent.
 */
@Getter
public class QuranFoundationException extends RuntimeException {

    /**
     * Content Sync's codes after which a sync starts again from a bootstrap (api-docs.quran.foundation, «Full copies
     * and recovery», read 2026-12-19): the token is invalid or too old, or it or the cursor belongs to another filter.
     */
    private static final List<String> BOOTSTRAP_AGAIN = List.of("resync_required", "token_filter_mismatch",
            "cursor_filter_mismatch");

    /** The HTTP status, or 0 when no answer came. */
    private final int status;

    /** The API's error type ({@code resync_required}, {@code rate_limit_exceeded} …), or empty. */
    private final String type;

    /**
     * Creates it.
     *
     * @param status the HTTP status, or 0
     * @param type   the API's error type, or empty
     * @param where  what was called (without its query: no token or key is ever in a message), and the API's own
     *               error message when it gives one
     */
    public QuranFoundationException(int status, String type, String where) {
        super("Quran Foundation answered " + status + " " + type + " for " + where);
        this.status = status;
        this.type = type;
    }

    /**
     * Whether Content Sync asks for a new bootstrap: one of its recovery codes, or {@code 410}, which it answers only
     * for {@code resync_required} — so that a change in how it names the error cannot stop the sync again. Since
     * 2026-12-25 it answers a token of another list of resources with a plain {@code 422 unprocessable_entity} whose
     * message names the {@code sync_token} (or the cursor): that asks for the same.
     *
     * @return {@code true} when the stored token must be dropped and the sync started again from a bootstrap
     */
    public boolean asksForBootstrap() {
        return status == 410 || BOOTSTRAP_AGAIN.contains(type)
                || status == 422 && (getMessage().contains("sync_token") || getMessage().contains("cursor"));
    }
}
