-- V1_20_0 — a book of virtues (F29; approved by the author on 2026-12-27): Ibn Kathir's «فضائل القرآن». Beside it Ibn
-- al-Qayyim's «الطب النبوي» joins the ruqyah (F38), whose kind is allowed already. Both are read from private files
-- (PrivateBookImport): their text is never in the repository. No stored row changes.

ALTER TABLE dua_book DROP CONSTRAINT ck_dua_book_kind;
ALTER TABLE dua_book ADD CONSTRAINT ck_dua_book_kind CHECK (kind IN ('DUA', 'RUQYAH', 'NAMES', 'ADHKAR', 'VIRTUES'));
