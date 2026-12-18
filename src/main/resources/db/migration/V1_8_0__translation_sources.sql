-- V1_8_0 — the translations of the meanings from two sources, QuranEnc and the Quran Foundation, each shown with its
-- own source (the author, 2026-12-18: «لو موجودة في مكانين … أعرض الاثنين ومع كل واحده هاتعرض المصدر بتاعها»; the
-- columns approved the same day — tajweed-docs/docs/plan/translations-quranenc-plan.md §3). QuranEnc's texts come from
-- its API, as IslamHouse asked on 2026-12-15, into the database only; no migration writes them. Every column:
-- docs/database/README.md.

ALTER TABLE translation DROP CONSTRAINT ck_translation_provider;
ALTER TABLE translation ADD CONSTRAINT ck_translation_provider CHECK (provider IN ('QURAN_FOUNDATION', 'QURANENC'));

ALTER TABLE translation ADD COLUMN source_key        varchar(60);
ALTER TABLE translation ADD COLUMN quranenc_key      varchar(60);
ALTER TABLE translation ADD COLUMN source_version    varchar(20);
ALTER TABLE translation ADD COLUMN source_updated_at timestamptz;
ALTER TABLE translation ADD COLUMN checked_at        timestamptz;

-- The rows kept so far are all the Quran Foundation's: their source key is their resource id, and the QuranEnc page that
-- reviewed each is the one in content/reviewed/translations.csv.
UPDATE translation SET source_key = pk_id::text;
UPDATE translation t SET quranenc_key = v.k
FROM (VALUES (20, 'english_saheeh'), (79, 'russian_aboadel'), (83, 'spanish_garcia'), (27, 'german_bubenheim'),
             (779, 'french_rashid'), (54, 'urdu_junagarhi'), (122, 'hindi_omari'), (134, 'indonesian_complex'),
             (218, 'japanese_saeedsato'), (109, 'chinese_makin'), (124, 'turkish_shahin'), (213, 'bengali_zakaria'),
             (135, 'persian_ih'), (1001, 'swahili_rwwad'), (115, 'hausa_gummi'), (103, 'portuguese_nasr'),
             (919, 'pashto_rwwad'), (868, 'uzbek_rwwad')) AS v(id, k)
WHERE t.pk_id = v.id;

ALTER TABLE translation ALTER COLUMN source_key SET NOT NULL;
ALTER TABLE translation ADD CONSTRAINT uk_translation_provider_source_key UNIQUE (provider, source_key);

-- QuranEnc gives a translator's notes apart from the text (the text keeps their marks, «[4]»): kept as received.
ALTER TABLE translation_text ADD COLUMN footnotes text;
