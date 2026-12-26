-- V1_15_0 — the Names of Allah (F39): «شرح أسماء الله الحسنى في ضوء الكتاب والسنة» by Sa'id ibn Ali ibn Wahf al-Qahtani, in
-- the tables of the duas. Approved by the author on 2026-12-26 (tajweed-docs/docs/plan/names-of-allah-plan.md §4). The rows
-- are written by V1_15_1__ImportNames from content/duas/names-sharh.json — the text of the printed edition, nothing typed.
-- Every column: docs/database/README.md.

ALTER TABLE dua_book DROP CONSTRAINT ck_dua_book_kind;
ALTER TABLE dua_book ADD CONSTRAINT ck_dua_book_kind CHECK (kind IN ('DUA', 'RUQYAH', 'NAMES'));

-- The Names, in the book's order and numbers. chapter_id: the entry that explains the Name; one entry can explain several.
-- name: as the entry's title writes it.
CREATE TABLE dua_name (
    pk_id      serial      CONSTRAINT pk_dua_name PRIMARY KEY,
    book_id    smallint    NOT NULL CONSTRAINT fk_dua_name_book REFERENCES dua_book (pk_id),
    chapter_id integer     NOT NULL CONSTRAINT fk_dua_name_chapter REFERENCES dua_chapter (pk_id),
    number     smallint    NOT NULL CONSTRAINT ck_dua_name_number CHECK (number BETWEEN 1 AND 99),
    name       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_dua_name_number UNIQUE (book_id, number)
);
CREATE INDEX ix_dua_name_chapter ON dua_name (chapter_id);
