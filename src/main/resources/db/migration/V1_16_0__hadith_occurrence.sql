-- V1_16_0 — every hadith of a book is kept (approved by the author on 2026-12-26). sunnah.com gives some hadiths of one
-- book the same number (two narrations under it), numbers a few as a list («4294, 4295, 4296, 4297, 4298») and one with
-- no number: the unique key and the length of the number refused them. No stored hadith changes.

ALTER TABLE sunnah_hadith ALTER COLUMN hadith_number TYPE varchar(100);
ALTER TABLE sunnah_hadith ADD COLUMN occurrence smallint NOT NULL DEFAULT 1
    CONSTRAINT ck_sunnah_hadith_occurrence CHECK (occurrence > 0);
ALTER TABLE sunnah_hadith DROP CONSTRAINT uk_sunnah_hadith;
ALTER TABLE sunnah_hadith ADD CONSTRAINT uk_sunnah_hadith UNIQUE (book_id, hadith_number, occurrence);

-- The books that hold fewer or more hadiths than sunnah.com counts are asked for again at the next sync.
UPDATE sunnah_book b SET fetched_at = NULL, updated_at = now()
WHERE b.number_of_hadith IS NOT NULL
  AND b.number_of_hadith <> (SELECT count(*) FROM sunnah_hadith h WHERE h.book_id = b.pk_id);
UPDATE sunnah_collection c SET fetched_at = NULL, updated_at = now()
WHERE EXISTS (SELECT 1 FROM sunnah_book b WHERE b.collection_id = c.pk_id AND b.fetched_at IS NULL);
UPDATE content_sync SET last_success_at = NULL, updated_at = now()
WHERE code = 'SUNNAH_COM' AND EXISTS (SELECT 1 FROM sunnah_book WHERE fetched_at IS NULL);
