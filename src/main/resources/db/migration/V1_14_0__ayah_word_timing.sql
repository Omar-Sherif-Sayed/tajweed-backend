-- V1_14_0 — when each word of an ayah is recited, for the lessons of tajweed (approved by the author on 2027-01-02). The rows come from the
-- Quran Foundation's Content API through WordTimingSync, at least every 7 days, and can be fetched again at any time.

-- A word in the recording that has one file for each ayah (audio_source of the kind AYAH_FILE). word: from 1, as the words of our Uthmani text
-- are counted, the basmala written before an ayah and the signs of stopping left out. An ayah is here whole or not at all.
CREATE TABLE ayah_word_timing (
    pk_id         serial      CONSTRAINT pk_ayah_word_timing PRIMARY KEY,
    recitation_id smallint    NOT NULL CONSTRAINT fk_ayah_word_timing_recitation REFERENCES recitation (pk_id),
    surah_id      smallint    NOT NULL CONSTRAINT fk_ayah_word_timing_surah REFERENCES surah (pk_id),
    ayah_number   smallint    NOT NULL CONSTRAINT ck_ayah_word_timing_ayah CHECK (ayah_number > 0),
    word          smallint    NOT NULL CONSTRAINT ck_ayah_word_timing_word CHECK (word > 0),
    start_ms      integer     NOT NULL CONSTRAINT ck_ayah_word_timing_start CHECK (start_ms >= 0),
    end_ms        integer     NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_ayah_word_timing_order CHECK (end_ms > start_ms),
    CONSTRAINT uk_ayah_word_timing UNIQUE (recitation_id, surah_id, ayah_number, word)
);
