package db.migration;

import java.time.LocalDate;

/**
 * Adds the reciters of the author's second message of 2026-12-01 ({@value #ADDED}): Ahmed Amer (the author's «أحمد محمد
 * عامر») and both moshafs of Mustafa Ismail, from the same checksummed mp3quran catalogue, with the checks of
 * {@link V1_11_1__AddReciters} — every surah file answered with audio ({@value #AUDIO_CHECK}), the timings of the timed
 * moshafs 203 and 288 checked against the Tanzil ayah count ({@value #TIMINGS_MANIFEST}).
 */
public class V1_11_2__AddReciters extends V1_11_1__AddReciters {

    /** The selection. */
    static final String ADDED = "content/reviewed/recitations-2026-12-01b.csv";

    /** Its SHA-256. */
    static final String ADDED_SHA256 = "682ffb590af9cad0b6682b39da4bc55394060c04a4bddd2469979d59c151de88";

    /** The audio check of the selection (HEAD of every file, 2026-12-01). */
    static final String AUDIO_CHECK = "content/reviewed/audio-check-2026-12-01b.csv";

    /** Its SHA-256. */
    static final String AUDIO_CHECK_SHA256 = "7e50b295d5b2d33b9a42f9b724a7c67f5190dc5228411917b1ebc311c3982ee9";

    /** The SHA-256 of every timing file fetched for moshafs 203 and 288. */
    static final String TIMINGS_MANIFEST = "content/mp3quran/timings/SHA256SUMS-2026-12-01b";

    /** Its SHA-256. */
    static final String TIMINGS_MANIFEST_SHA256 = "26d0ecaa2dd54c02c0f7f33d3753535bdfc5e3aa497b5e0d60b54cf7bd0bdc51";

    /** Creates the migration. */
    public V1_11_2__AddReciters() {
        super(new String[] {ADDED, ADDED_SHA256, AUDIO_CHECK, AUDIO_CHECK_SHA256, TIMINGS_MANIFEST,
            TIMINGS_MANIFEST_SHA256, "2026_12_01B", "2026-12-01 (second message)", "203, 288"},
            LocalDate.of(2026, 12, 1));
    }
}
