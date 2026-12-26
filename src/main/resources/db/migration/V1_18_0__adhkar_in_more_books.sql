-- V1_18_0 — the adhkar in more than one book (F12; approved by the author on 2026-12-27). al-Nawawi's «الأذكار» has 359
-- chapters under 23 parts («كتاب أذكار الصيام» …); 32 of them stand in no part. The book itself is read from a private file
-- (PrivateBookImport): its text is never in the repository. «حصن المسلم» keeps its own tables. No stored row changes.

ALTER TABLE dua_book DROP CONSTRAINT ck_dua_book_kind;
ALTER TABLE dua_book ADD CONSTRAINT ck_dua_book_kind CHECK (kind IN ('DUA', 'RUQYAH', 'NAMES', 'ADHKAR'));
ALTER TABLE dua_chapter ADD COLUMN part text;
