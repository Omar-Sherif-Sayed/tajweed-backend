-- V1_4_0 — the tafsirs and the translations of the meanings — filled at run time through the Quran Foundation's Content Sync, never by a migration.
-- Squashed on 2026-12-01 before the first deployment (the author's decision: tajweed-docs/docs/plan/review-2026-12-01.md
-- §3): the statements below are those of the earlier migrations named in each part, unchanged.

-- ---- formerly V1_6_0 — the tafsir module (F5, F26; 2026-11-22). No migration writes these rows: the running backend fills them
-- through the Quran Foundation's Content Sync — their terms: «Content Sync is the only permitted path for obtaining
-- and maintaining an offline copy», synced at least every 7 days; their content is never committed to a repository.
-- The tafsirs synced are chosen in content/reviewed/tafsirs.csv. Every column: docs/database/README.md.

CREATE TABLE tafsir (
    pk_id      integer      CONSTRAINT pk_tafsir PRIMARY KEY,
    provider   varchar(20)  NOT NULL CONSTRAINT ck_tafsir_provider CHECK (provider IN ('QURAN_FOUNDATION')),
    name_ar    varchar(300),
    name_en    varchar(300) NOT NULL,
    author_ar  varchar(300),
    author_en  varchar(300),
    language   varchar(50)  NOT NULL,
    sort_order smallint     NOT NULL CONSTRAINT uk_tafsir_sort_order UNIQUE,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
);

-- One row per record of the provider: a text covering one ayah or a range (ayah_id .. ayah_to_id, our ayah ids).
CREATE TABLE tafsir_text (
    pk_id            serial      CONSTRAINT pk_tafsir_text PRIMARY KEY,
    tafsir_id        integer     NOT NULL CONSTRAINT fk_tafsir_text_tafsir REFERENCES tafsir (pk_id) ON DELETE CASCADE,
    source_record_id integer     NOT NULL,
    ayah_id          smallint    NOT NULL CONSTRAINT fk_tafsir_text_ayah REFERENCES ayah (pk_id),
    ayah_to_id       smallint    NOT NULL CONSTRAINT fk_tafsir_text_ayah_to REFERENCES ayah (pk_id),
    text             text        NOT NULL,
    synced_at        timestamptz NOT NULL,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_tafsir_text_record UNIQUE (tafsir_id, source_record_id),
    CONSTRAINT ck_tafsir_text_range CHECK (ayah_to_id >= ayah_id)
);
CREATE INDEX ix_tafsir_text_ayah ON tafsir_text (ayah_id, ayah_to_id);

-- ---- formerly V1_10_0 — the translations of the meanings (§8.9), approved by the author on 2026-12-01 (the columns proposed in
-- tajweed-docs/docs/data-sources/candidates-2026-11-27.md §1.1). No migration writes these rows: the running backend
-- keeps the chosen translations (content/reviewed/translations.csv) through the Quran Foundation's Content Sync —
-- their only permitted way to keep a copy, synced at least every 7 days; their content is never committed to a
-- repository. The text is stored as received. Every column: docs/database/README.md.

-- From two sources, QuranEnc and the Quran Foundation, each shown with its own source (the author, 2026-12-18:
-- tajweed-docs/docs/plan/translations-quranenc-plan.md §3). source_key: the provider's own key of the translation; quranenc_key: the
-- QuranEnc page that reviewed it. footnotes: QuranEnc gives a translator's notes apart from the text (the text keeps their marks,
-- «[4]»): kept as received.
CREATE TABLE translation (
    pk_id      integer      CONSTRAINT pk_translation PRIMARY KEY,
    provider   varchar(20)  NOT NULL CONSTRAINT ck_translation_provider CHECK (provider IN ('QURAN_FOUNDATION', 'QURANENC')),
    name       varchar(300) NOT NULL,
    translator varchar(300) NOT NULL,
    language   varchar(8)   NOT NULL,
    sort_order smallint     NOT NULL CONSTRAINT uk_translation_sort_order UNIQUE,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now(),
    source_key        varchar(60) NOT NULL,
    quranenc_key      varchar(60),
    source_version    varchar(20),
    source_updated_at timestamptz,
    checked_at        timestamptz,
    CONSTRAINT uk_translation_provider_source_key UNIQUE (provider, source_key)
);

CREATE TABLE translation_text (
    pk_id            serial      CONSTRAINT pk_translation_text PRIMARY KEY,
    translation_id   integer     NOT NULL CONSTRAINT fk_translation_text_translation REFERENCES translation (pk_id) ON DELETE CASCADE,
    source_record_id integer     NOT NULL,
    ayah_id          smallint    NOT NULL CONSTRAINT fk_translation_text_ayah REFERENCES ayah (pk_id),
    text             text        NOT NULL,
    synced_at        timestamptz NOT NULL,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    footnotes        text,
    CONSTRAINT uk_translation_text_record UNIQUE (translation_id, source_record_id)
);
CREATE INDEX ix_translation_text_ayah ON translation_text (ayah_id);
