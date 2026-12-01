-- V1_10_0 — the translations of the meanings (§8.9), approved by the author on 2026-12-01 (the columns proposed in
-- tajweed-docs/docs/data-sources/candidates-2026-11-27.md §1.1). No migration writes these rows: the running backend
-- keeps the chosen translations (content/reviewed/translations.csv) through the Quran Foundation's Content Sync —
-- their only permitted way to keep a copy, synced at least every 7 days; their content is never committed to a
-- repository. The text is stored as received. Every column: docs/database/README.md.

CREATE TABLE translation (
    pk_id      integer      CONSTRAINT pk_translation PRIMARY KEY,
    provider   varchar(20)  NOT NULL CONSTRAINT ck_translation_provider CHECK (provider IN ('QURAN_FOUNDATION')),
    name       varchar(300) NOT NULL,
    translator varchar(300) NOT NULL,
    language   varchar(8)   NOT NULL,
    sort_order smallint     NOT NULL CONSTRAINT uk_translation_sort_order UNIQUE,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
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
    CONSTRAINT uk_translation_text_record UNIQUE (translation_id, source_record_id)
);
CREATE INDEX ix_translation_text_ayah ON translation_text (ayah_id);
