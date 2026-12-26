-- V1_17_0 — the Names of Allah in more than one book (F39; approved by the author on 2026-12-27). The text of al-Zajjaj's
-- book names almost none of its printed pages, and al-Khattabi numbers 100 entries. The two books themselves are read
-- from private files (NameBookImport): their text is never in the repository. No stored row changes.

ALTER TABLE dua_chapter ALTER COLUMN page DROP NOT NULL;
ALTER TABLE dua_item ALTER COLUMN page DROP NOT NULL;
ALTER TABLE dua_name DROP CONSTRAINT ck_dua_name_number;
ALTER TABLE dua_name ADD CONSTRAINT ck_dua_name_number CHECK (number BETWEEN 1 AND 100);
