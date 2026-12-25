-- V1_12_0 — from a word of an ayah to its root in the dictionary (F52; approved by the author on 2026-12-26:
-- tajweed-docs/docs/plan/ayah-word-dictionary-plan.md). Positions and roots only: the text of the ayah stays in ayah.text_uthmani
-- and is not touched. The rows are read at run time from the Quranic Arabic Corpus, never from a file of this repository.
-- Every column: docs/database/README.md.

CREATE TABLE ayah_word_root (
    ayah_id integer     NOT NULL CONSTRAINT fk_ayah_word_root_ayah REFERENCES ayah (pk_id),
    word    smallint    NOT NULL CONSTRAINT ck_ayah_word_root_word CHECK (word >= 0),
    root    varchar(20) NOT NULL,
    CONSTRAINT pk_ayah_word_root PRIMARY KEY (ayah_id, word, root)
);

CREATE INDEX ix_ayah_word_root_root ON ayah_word_root (root);
