-- V1_11_0 — the other 45 books of the Arabic dictionary (F52; approved by the author on 2026-12-25:
-- tajweed-docs/docs/plan/dictionary-plan.md). The kind of a book, the longest titles and chapters of the new books, and the
-- entries whose page the source does not give. No row is removed. Every column: docs/database/README.md.

ALTER TABLE dictionary ADD COLUMN category varchar(20);
UPDATE dictionary SET category = CASE WHEN code IN ('mufradat', 'nihaya') THEN 'GHARIB' ELSE 'LANGUAGE' END;
ALTER TABLE dictionary ALTER COLUMN category SET NOT NULL;
ALTER TABLE dictionary ADD CONSTRAINT ck_dictionary_category
    CHECK (category IN ('LANGUAGE', 'GHARIB', 'TERMS', 'TOPICS', 'COLLOQUIAL'));

ALTER TABLE dictionary_entry ALTER COLUMN head TYPE varchar(300);
ALTER TABLE dictionary_entry ALTER COLUMN chapter TYPE varchar(400);
ALTER TABLE dictionary_entry ALTER COLUMN page DROP NOT NULL;

-- What a search needs to count and order its results, without reading the entries themselves.
CREATE INDEX ix_dictionary_entry_place ON dictionary_entry (pk_id) INCLUDE (dictionary_id, position);
