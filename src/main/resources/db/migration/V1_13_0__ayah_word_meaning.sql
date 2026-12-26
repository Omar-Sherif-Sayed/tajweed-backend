-- V1_13_0 — the meanings of an ayah's difficult words (F34; approved by the author on 2026-12-26:
-- tajweed-docs/docs/plan/ayah-short-meaning-plan.md). No row is written here: QuranEnc's text comes from its API at run time and is kept
-- in the database only; the second table holds positions, no text. No existing table changes. Every column: docs/database/README.md.

CREATE TABLE ayah_word_meaning (
    ayah_id    integer     NOT NULL CONSTRAINT pk_ayah_word_meaning PRIMARY KEY
                           CONSTRAINT fk_ayah_word_meaning_ayah REFERENCES ayah (pk_id),
    text       text        NOT NULL CONSTRAINT ck_ayah_word_meaning_text CHECK (text <> ''),
    synced_at  timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE dictionary_entry_ayah (
    entry_id   integer  NOT NULL CONSTRAINT fk_dictionary_entry_ayah_entry REFERENCES dictionary_entry (pk_id) ON DELETE CASCADE,
    ayah_id    integer  NOT NULL CONSTRAINT fk_dictionary_entry_ayah_ayah REFERENCES ayah (pk_id),
    first_word smallint NOT NULL CONSTRAINT ck_dictionary_entry_ayah_first_word CHECK (first_word >= 0),
    last_word  smallint NOT NULL,
    CONSTRAINT pk_dictionary_entry_ayah PRIMARY KEY (entry_id, ayah_id),
    CONSTRAINT ck_dictionary_entry_ayah_last_word CHECK (last_word >= first_word)
);

CREATE INDEX ix_dictionary_entry_ayah_ayah ON dictionary_entry_ayah (ayah_id);
