-- V1_22_0 — the books of knowledge, «كتب العلم» (F54, F14; approved by the author on 2026-12-29): whole books of the scholars that no
-- section holds yet, first the five on death and the hereafter by al-Bayhaqi, al-Qurtubi, Ibn al-Qayyim and Ibn Rajab. They are read
-- from private files (PrivateBookImport): their text is never in the repository. No new table or column, and no stored row changes.

ALTER TABLE dua_book DROP CONSTRAINT ck_dua_book_kind;
ALTER TABLE dua_book ADD CONSTRAINT ck_dua_book_kind CHECK (kind IN ('DUA', 'RUQYAH', 'NAMES', 'ADHKAR', 'VIRTUES', 'KNOWLEDGE'));
