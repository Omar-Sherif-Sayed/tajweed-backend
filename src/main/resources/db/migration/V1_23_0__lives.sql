-- V1_23_0 — the Lives, «السير» (approved by the author on 2026-12-30): the prophets, the Seerah, the Companions (with the Caliphs) and the
-- scholars. Nothing is copied: a row points to the chapter, the hadith, the ayah or the book in its own table. The rows are written by
-- LifeImport from content/reviewed/lives.json, which holds names, keys and dates only, and can be written again at any time.

-- A prophet, an event of the Seerah, a Companion or a scholar. died_ah: null when no source records it here. status: only a REVIEWED
-- one is shown.
CREATE TABLE life (
    pk_id      smallint    CONSTRAINT pk_life PRIMARY KEY,
    part       varchar(20) NOT NULL CONSTRAINT ck_life_part CHECK (part IN ('PROPHET', 'SEERAH', 'COMPANION', 'SCHOLAR')),
    code       varchar(60) NOT NULL,
    position   smallint    NOT NULL CONSTRAINT ck_life_position CHECK (position > 0),
    name_ar    text        NOT NULL,
    died_ah    smallint    CONSTRAINT ck_life_died_ah CHECK (died_ah > 0),
    status     varchar(20) NOT NULL CONSTRAINT ck_life_status CHECK (status IN ('DRAFT', 'REVIEWED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_life_code UNIQUE (part, code),
    CONSTRAINT uk_life_position UNIQUE (part, position)
);

-- A stage of the Seerah, a group of Companions or of scholars. chapter_from, chapter_to: its chapters of Ibn Hisham, or null.
CREATE TABLE life_group (
    pk_id        smallint    CONSTRAINT pk_life_group PRIMARY KEY,
    part         varchar(20) NOT NULL CONSTRAINT ck_life_group_part CHECK (part IN ('PROPHET', 'SEERAH', 'COMPANION', 'SCHOLAR')),
    code         varchar(40) NOT NULL,
    position     smallint    NOT NULL CONSTRAINT ck_life_group_position CHECK (position > 0),
    name_ar      text        NOT NULL,
    chapter_from smallint,
    chapter_to   smallint,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_life_group_code UNIQUE (part, code),
    CONSTRAINT uk_life_group_position UNIQUE (part, position),
    CONSTRAINT ck_life_group_chapters CHECK (num_nonnulls(chapter_from, chapter_to) IN (0, 2)
                                             AND (chapter_from IS NULL OR (chapter_from > 0 AND chapter_to >= chapter_from)))
);

-- A life in a group; one Companion may be in several.
CREATE TABLE life_group_member (
    pk_id      serial      CONSTRAINT pk_life_group_member PRIMARY KEY,
    group_id   smallint    NOT NULL CONSTRAINT fk_life_group_member_group REFERENCES life_group (pk_id) ON DELETE CASCADE,
    life_id    smallint    NOT NULL CONSTRAINT fk_life_group_member_life REFERENCES life (pk_id) ON DELETE CASCADE,
    position   smallint    NOT NULL CONSTRAINT ck_life_group_member_position CHECK (position > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_life_group_member UNIQUE (group_id, life_id),
    CONSTRAINT uk_life_group_member_position UNIQUE (group_id, position)
);
CREATE INDEX ix_life_group_member_life ON life_group_member (life_id);

-- A hadith a group opens with.
CREATE TABLE life_group_hadith (
    pk_id            serial      CONSTRAINT pk_life_group_hadith PRIMARY KEY,
    group_id         smallint    NOT NULL CONSTRAINT fk_life_group_hadith_group REFERENCES life_group (pk_id) ON DELETE CASCADE,
    position         smallint    NOT NULL CONSTRAINT ck_life_group_hadith_position CHECK (position > 0),
    sunnah_hadith_id integer     NOT NULL CONSTRAINT fk_life_group_hadith_sunnah REFERENCES sunnah_hadith (pk_id) ON DELETE CASCADE,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_life_group_hadith_position UNIQUE (group_id, position)
);
CREATE INDEX ix_life_group_hadith_sunnah ON life_group_hadith (sunnah_hadith_id);

-- A chapter of a book in a life: exactly one of the three. It goes when its chapter goes (a book read again); LifeImport writes it back.
-- date_words: the date in the chapter's own words, compared with it at import, or null.
CREATE TABLE life_chapter (
    pk_id             serial      CONSTRAINT pk_life_chapter PRIMARY KEY,
    life_id           smallint    NOT NULL CONSTRAINT fk_life_chapter_life REFERENCES life (pk_id) ON DELETE CASCADE,
    position          smallint    NOT NULL CONSTRAINT ck_life_chapter_position CHECK (position > 0),
    sunnah_chapter_id integer     CONSTRAINT fk_life_chapter_sunnah REFERENCES sunnah_chapter (pk_id) ON DELETE CASCADE,
    hadith_chapter_id integer     CONSTRAINT fk_life_chapter_hadith REFERENCES hadith_chapter (pk_id) ON DELETE CASCADE,
    dua_chapter_id    integer     CONSTRAINT fk_life_chapter_dua REFERENCES dua_chapter (pk_id) ON DELETE CASCADE,
    date_words        text,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_life_chapter_position UNIQUE (life_id, position),
    CONSTRAINT ck_life_chapter_one CHECK (num_nonnulls(sunnah_chapter_id, hadith_chapter_id, dua_chapter_id) = 1)
);
CREATE INDEX ix_life_chapter_sunnah ON life_chapter (sunnah_chapter_id);
CREATE INDEX ix_life_chapter_hadith ON life_chapter (hadith_chapter_id);
CREATE INDEX ix_life_chapter_dua ON life_chapter (dua_chapter_id);

-- An ayah in which a prophet's name itself stands. times: how many times.
CREATE TABLE life_ayah (
    pk_id      serial      CONSTRAINT pk_life_ayah PRIMARY KEY,
    life_id    smallint    NOT NULL CONSTRAINT fk_life_ayah_life REFERENCES life (pk_id) ON DELETE CASCADE,
    surah_id   smallint    NOT NULL CONSTRAINT fk_life_ayah_surah REFERENCES surah (pk_id),
    ayah       smallint    NOT NULL CONSTRAINT ck_life_ayah_ayah CHECK (ayah > 0),
    times      smallint    NOT NULL CONSTRAINT ck_life_ayah_times CHECK (times > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_life_ayah UNIQUE (life_id, surah_id, ayah)
);

-- A kinship the Quran states, with the ayah that states it.
CREATE TABLE life_link (
    pk_id          serial      CONSTRAINT pk_life_link PRIMARY KEY,
    life_id        smallint    NOT NULL CONSTRAINT fk_life_link_life REFERENCES life (pk_id) ON DELETE CASCADE,
    linked_life_id smallint    NOT NULL CONSTRAINT fk_life_link_linked REFERENCES life (pk_id) ON DELETE CASCADE,
    kind           varchar(20) NOT NULL CONSTRAINT ck_life_link_kind CHECK (kind IN ('CHILD', 'BROTHER')),
    surah_id       smallint    NOT NULL CONSTRAINT fk_life_link_surah REFERENCES surah (pk_id),
    ayah           smallint    NOT NULL CONSTRAINT ck_life_link_ayah CHECK (ayah > 0),
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_life_link_other CHECK (linked_life_id <> life_id),
    CONSTRAINT uk_life_link UNIQUE (life_id, linked_life_id)
);
CREATE INDEX ix_life_link_linked ON life_link (linked_life_id);

-- A scholar's book that the library holds: exactly one of the four.
CREATE TABLE life_book (
    pk_id                serial      CONSTRAINT pk_life_book PRIMARY KEY,
    life_id              smallint    NOT NULL CONSTRAINT fk_life_book_life REFERENCES life (pk_id) ON DELETE CASCADE,
    position             smallint    NOT NULL CONSTRAINT ck_life_book_position CHECK (position > 0),
    sunnah_collection_id integer     CONSTRAINT fk_life_book_sunnah REFERENCES sunnah_collection (pk_id) ON DELETE CASCADE,
    hadith_book_id       smallint    CONSTRAINT fk_life_book_hadith REFERENCES hadith_book (pk_id) ON DELETE CASCADE,
    dua_book_id          smallint    CONSTRAINT fk_life_book_dua REFERENCES dua_book (pk_id) ON DELETE CASCADE,
    tafsir_id            integer     CONSTRAINT fk_life_book_tafsir REFERENCES tafsir (pk_id) ON DELETE CASCADE,
    created_at           timestamptz NOT NULL DEFAULT now(),
    updated_at           timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_life_book_position UNIQUE (life_id, position),
    CONSTRAINT ck_life_book_one CHECK (num_nonnulls(sunnah_collection_id, hadith_book_id, dua_book_id, tafsir_id) = 1)
);
CREATE INDEX ix_life_book_sunnah ON life_book (sunnah_collection_id);
CREATE INDEX ix_life_book_hadith ON life_book (hadith_book_id);
CREATE INDEX ix_life_book_dua ON life_book (dua_book_id);
CREATE INDEX ix_life_book_tafsir ON life_book (tafsir_id);
