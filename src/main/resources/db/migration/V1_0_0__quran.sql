-- V1_0_0 — the Quran: the record of every content file, the surahs and ayahs, the search text, the printed lines and the printed letter shapes. Their rows: V1_0_1 – V1_0_3 (the Quran text, its search text, the lines); qf_mushaf_word by the Quran Foundation's Content Sync.
-- Squashed on 2026-12-01 before the first deployment (the author's decision: tajweed-docs/docs/plan/review-2026-12-01.md
-- §3): the statements below are those of the earlier migrations named in each part, unchanged.

-- ---- formerly V1_1_0 — the content_source, surah and ayah tables (phase 1, P1-B1; 2026-11-21).
-- Every column and where its value comes from: docs/database/README.md. The rows are written by the next migration
-- (V1_0_1__ImportQuranText), which verifies every source file's SHA-256 first.

CREATE TABLE content_source (
    pk_id         serial       CONSTRAINT pk_content_source PRIMARY KEY,
    code          varchar(50)  NOT NULL CONSTRAINT uk_content_source_code UNIQUE,
    name          varchar(200) NOT NULL,
    resource_path varchar(300) NOT NULL,
    sha256        varchar(64)  NOT NULL CONSTRAINT ck_content_source_sha256 CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    licence       varchar(100) NOT NULL,
    source_url    varchar(300) NOT NULL,
    obtained_on   date         NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE surah (
    pk_id                smallint     CONSTRAINT pk_surah PRIMARY KEY
                                      CONSTRAINT ck_surah_number CHECK (pk_id BETWEEN 1 AND 114),
    name_ar              varchar(50)  NOT NULL,
    name_transliteration varchar(50)  NOT NULL,
    name_en              varchar(100) NOT NULL,
    revelation_type      varchar(10)  NOT NULL
                                      CONSTRAINT ck_surah_revelation_type CHECK (revelation_type IN ('MECCAN', 'MEDINAN')),
    revelation_order     smallint     NOT NULL CONSTRAINT uk_surah_revelation_order UNIQUE,
    ayah_count           smallint     NOT NULL CONSTRAINT ck_surah_ayah_count CHECK (ayah_count > 0),
    created_at           timestamptz  NOT NULL DEFAULT now(),
    updated_at           timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE ayah (
    pk_id              integer     CONSTRAINT pk_ayah PRIMARY KEY
                                   CONSTRAINT ck_ayah_id CHECK (pk_id BETWEEN 1 AND 6236),
    surah_id           smallint    NOT NULL CONSTRAINT fk_ayah_surah REFERENCES surah (pk_id),
    number_in_surah    smallint    NOT NULL CONSTRAINT ck_ayah_number CHECK (number_in_surah > 0),
    text_uthmani       text        NOT NULL,
    basmala_word_count smallint    NOT NULL DEFAULT 0
                                   CONSTRAINT ck_ayah_basmala_word_count CHECK (basmala_word_count IN (0, 4)),
    page               smallint    NOT NULL CONSTRAINT ck_ayah_page CHECK (page BETWEEN 1 AND 604),
    juz                smallint    NOT NULL CONSTRAINT ck_ayah_juz CHECK (juz BETWEEN 1 AND 30),
    hizb_quarter       smallint    NOT NULL CONSTRAINT ck_ayah_hizb_quarter CHECK (hizb_quarter BETWEEN 1 AND 240),
    sajdah_type        varchar(15) CONSTRAINT ck_ayah_sajdah_type CHECK (sajdah_type IN ('RECOMMENDED', 'OBLIGATORY')),
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_ayah_surah_number UNIQUE (surah_id, number_in_surah)
);

CREATE INDEX ix_ayah_page ON ayah (page);
CREATE INDEX ix_ayah_juz ON ayah (juz);
CREATE INDEX ix_ayah_hizb_quarter ON ayah (hizb_quarter);

-- ---- formerly V1_2_0 — the search text (F16, AGENTS.md §8.1; P1-D3; 2026-11-21).
-- The same 6,236 ayahs in everyday spelling, from Tanzil «Simple» (with tashkeel) and «Simple (Clean)» (without),
-- byte for byte. Used only to search — never displayed. Written by V1_0_2__ImportQuranSearchText after its checks.

CREATE TABLE ayah_search_text (
    ayah_id           integer     CONSTRAINT pk_ayah_search_text PRIMARY KEY
                                  CONSTRAINT fk_ayah_search_text_ayah REFERENCES ayah (pk_id),
    text_simple       text        NOT NULL,
    text_simple_clean text        NOT NULL,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now()
);

-- ---- formerly V1_7_0 — the lines of the printed Madinah mushaf, 1405H (F2, AGENTS.md §8.1; P0-12; approved by the author 2026-11-26).
-- 604 pages: 15 lines each (pages 1 and 2: 8). A line is a surah header, the basmala, or a run of the Tanzil text's
-- space-separated words — from (first_ayah_id, first_word) to (last_ayah_id, last_word), words counted from 0 in
-- ayah.text_uthmani. Only positions are stored: the text itself is always Tanzil's (§6.1). Where the lines break comes
-- from the DigitalKhatt old-Madinah layout (MIT); written by V1_0_3__ImportMushafLines after its checks.

CREATE TABLE mushaf_line (
    pk_id         serial      CONSTRAINT pk_mushaf_line PRIMARY KEY,
    page          smallint    NOT NULL CONSTRAINT ck_mushaf_line_page CHECK (page BETWEEN 1 AND 604),
    line          smallint    NOT NULL CONSTRAINT ck_mushaf_line_line CHECK (line BETWEEN 1 AND 15),
    kind          varchar(12) NOT NULL
                              CONSTRAINT ck_mushaf_line_kind CHECK (kind IN ('SURAH_HEADER', 'BASMALA', 'TEXT')),
    surah_number  smallint    CONSTRAINT fk_mushaf_line_surah REFERENCES surah (pk_id),
    first_ayah_id integer     CONSTRAINT fk_mushaf_line_first_ayah REFERENCES ayah (pk_id),
    first_word    smallint    CONSTRAINT ck_mushaf_line_first_word CHECK (first_word >= 0),
    last_ayah_id  integer     CONSTRAINT fk_mushaf_line_last_ayah REFERENCES ayah (pk_id),
    last_word     smallint    CONSTRAINT ck_mushaf_line_last_word CHECK (last_word >= 0),
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_mushaf_line_page_line UNIQUE (page, line),
    -- A surah header or a basmala names its surah and holds no words; a text line holds words and names no surah.
    CONSTRAINT ck_mushaf_line_shape CHECK (
        (kind = 'TEXT' AND surah_number IS NULL AND first_ayah_id IS NOT NULL AND first_word IS NOT NULL
            AND last_ayah_id IS NOT NULL AND last_word IS NOT NULL AND last_ayah_id >= first_ayah_id)
        OR (kind <> 'TEXT' AND surah_number IS NOT NULL AND first_ayah_id IS NULL AND first_word IS NULL
            AND last_ayah_id IS NULL AND last_word IS NULL))
);

-- ---- formerly V1_8_0 — the printed letter shapes of the 1405H mushaf (the author, 2026-11-27): the words of the Quran Foundation's
-- mushaf 2, «QCF V1 — King Fahd Complex Mushaf 1405 hijri print», each as the glyph of its page's QCF V1 font, with
-- its page, line and order. No migration writes these rows: the running backend fills them through the Quran
-- Foundation's Content Sync (resource mushafs:2) — their terms: Content Sync is the only permitted path for an offline
-- copy, synced at least every 7 days; their content is never committed to a repository. The text shown, copied and
-- searched stays Tanzil's (§6.1); a glyph only draws it. Every column: docs/database/README.md.

CREATE TABLE qf_mushaf_word (
    pk_id      serial      CONSTRAINT pk_qf_mushaf_word PRIMARY KEY,
    mushaf_id  smallint    NOT NULL,
    qf_word_id integer     NOT NULL,
    ayah_id    smallint    NOT NULL CONSTRAINT fk_qf_mushaf_word_ayah REFERENCES ayah (pk_id),
    position   smallint    NOT NULL CONSTRAINT ck_qf_mushaf_word_position CHECK (position >= 1),
    char_type  varchar(4)  NOT NULL CONSTRAINT ck_qf_mushaf_word_char_type CHECK (char_type IN ('word', 'end')),
    page       smallint    NOT NULL CONSTRAINT ck_qf_mushaf_word_page CHECK (page BETWEEN 1 AND 604),
    line       smallint    NOT NULL CONSTRAINT ck_qf_mushaf_word_line CHECK (line BETWEEN 1 AND 15),
    glyph      varchar(8)  NOT NULL,
    synced_at  timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_qf_mushaf_word UNIQUE (mushaf_id, qf_word_id)
);
CREATE INDEX ix_qf_mushaf_word_page ON qf_mushaf_word (mushaf_id, page, position);
