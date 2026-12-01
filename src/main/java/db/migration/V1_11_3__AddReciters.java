package db.migration;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * Adds the reciters the agent recommended on 2026-12-01 and the author accepted ({@value #ADDED}): 24 reciters, every
 * mp3quran moshaf of each — the other riwayat as listening only — and their EveryAyah folders, with the checks of
 * {@link V1_11_1__AddReciters}: every file answered with audio ({@value #AUDIO_CHECK}), the timings of the 17 timed
 * Hafs moshafs checked against the Tanzil ayah count ({@value #TIMINGS_MANIFEST}), the four surahs whose timings fail
 * left out with their reasons ({@value #EXCLUSIONS}).
 */
public class V1_11_3__AddReciters extends V1_11_1__AddReciters {

    /** The selection. */
    static final String ADDED = "content/reviewed/recitations-2026-12-01c.csv";

    /** Its SHA-256. */
    static final String ADDED_SHA256 = "3d795a6a969332e4e03f70e3b7da7c714b86ba45126fb2e6aae4f24c651a8d53";

    /** The audio check of the selection (HEAD of every file, 2026-12-01). */
    static final String AUDIO_CHECK = "content/reviewed/audio-check-2026-12-01c.csv";

    /** Its SHA-256. */
    static final String AUDIO_CHECK_SHA256 = "531cb2c96095cf7793b0538a605605cac79d107a23ad891d278df02e58439409";

    /** The SHA-256 of every timing file fetched for the 17 timed moshafs. */
    static final String TIMINGS_MANIFEST = "content/mp3quran/timings/SHA256SUMS-2026-12-01c";

    /** Its SHA-256. */
    static final String TIMINGS_MANIFEST_SHA256 = "478a8a54a4bf6f47295bd945f262a984481152a83f9a17913e094e76f0214896";

    /** The timing files that fail the checks, left out with their reasons. */
    static final String EXCLUSIONS = "content/reviewed/timing-exclusions-2026-12-01c.csv";

    /** Its SHA-256. */
    static final String EXCLUSIONS_SHA256 = "40d91884f52fc24cda3798c2653db2b7b6ada4e58b6db5be9be1ef11314ba11b";

    /** Creates the migration. */
    public V1_11_3__AddReciters() {
        super(new String[] {ADDED, ADDED_SHA256, AUDIO_CHECK, AUDIO_CHECK_SHA256, TIMINGS_MANIFEST,
            TIMINGS_MANIFEST_SHA256, "2026_12_01C", "2026-12-01 (recommended)",
            "123, 4, 86, 89, 20, 109, 76, 43, 62, 67, 49, 60, 46, 245, 232, 9, 258"}, LocalDate.of(2026, 12, 1));
    }

    /**
     * The other riwayat of these reciters are added, as listening only.
     *
     * @return {@code true}
     */
    @Override
    protected boolean allowsOtherRiwayat() {
        return true;
    }

    /**
     * The four failing surahs, each with its reason.
     *
     * @return {@code "read|surah"} of each
     * @throws IOException if the file cannot be read
     */
    @Override
    protected Set<String> exclusions() throws IOException {
        Set<String> out = new HashSet<>();
        for (String[] row : V1_3_1__ImportRecitations.csv(V1_3_1__ImportRecitations.text(EXCLUSIONS, EXCLUSIONS_SHA256),
                3)) {
            if (row[2].isBlank()) {
                throw new IllegalStateException("Reciter addition stopped — an exclusion without its reason");
            }
            out.add(row[0] + "|" + row[1]);
        }
        return out;
    }

    /**
     * The exclusions file, recorded with the other files.
     *
     * @return its row
     */
    @Override
    protected String[][] extraSources() {
        return new String[][] {
            {"TIMING_EXCLUSIONS_2026_12_01C", "Timing exclusions of the reciters added on 2026-12-01 (recommended)",
                EXCLUSIONS, EXCLUSIONS_SHA256, "MIT (this project)",
                "https://github.com/Omar-Sherif-Sayed/tajweed-backend"},
        };
    }
}
