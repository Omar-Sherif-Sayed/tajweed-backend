-- V1_11_0 — the topics, «أبواب العلم» (approved by the author on 2026-12-29): a subject gathers the ayahs and the chapters of the
-- books that speak of it. Nothing is copied: a row points to the chapter or the ayahs in their own tables. The rows are written by
-- TopicImport from content/reviewed/topics.json, which holds keys only, and can be written again at any time.

-- A group of subjects («الموت والآخرة»).
CREATE TABLE topic_group (
    pk_id      smallint    CONSTRAINT pk_topic_group PRIMARY KEY,
    code       varchar(40) NOT NULL CONSTRAINT uk_topic_group_code UNIQUE,
    position   smallint    NOT NULL CONSTRAINT uk_topic_group_position UNIQUE CONSTRAINT ck_topic_group_position CHECK (position > 0),
    name_ar    text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- A subject («يوم القيامة»). status: only a REVIEWED one is shown.
CREATE TABLE topic (
    pk_id      smallint    CONSTRAINT pk_topic PRIMARY KEY,
    group_id   smallint    NOT NULL CONSTRAINT fk_topic_group REFERENCES topic_group (pk_id),
    code       varchar(60) NOT NULL CONSTRAINT uk_topic_code UNIQUE,
    position   smallint    NOT NULL CONSTRAINT ck_topic_position CHECK (position > 0),
    name_ar    text        NOT NULL,
    status     varchar(20) NOT NULL CONSTRAINT ck_topic_status CHECK (status IN ('DRAFT', 'REVIEWED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_topic_position UNIQUE (group_id, position)
);

-- A station of a subject's path. title: words of the scholar's own chapter title.
CREATE TABLE topic_station (
    pk_id      serial      CONSTRAINT pk_topic_station PRIMARY KEY,
    topic_id   smallint    NOT NULL CONSTRAINT fk_topic_station_topic REFERENCES topic (pk_id) ON DELETE CASCADE,
    position   smallint    NOT NULL CONSTRAINT ck_topic_station_position CHECK (position > 0),
    title      text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_topic_station_position UNIQUE (topic_id, position)
);

-- A chapter of a book in a station: exactly one of the four. It goes when its chapter goes (a book read again); TopicImport writes it back.
-- item_from, item_to: the first and the last of some texts of a scholar's chapter, by their places in it (book_item.position): what a
-- geographer says of the mines lies inside a long part. Both NULL for the whole chapter.
CREATE TABLE topic_station_chapter (
    pk_id                  serial      CONSTRAINT pk_topic_station_chapter PRIMARY KEY,
    station_id             integer     NOT NULL CONSTRAINT fk_topic_station_chapter_station REFERENCES topic_station (pk_id) ON DELETE CASCADE,
    position               smallint    NOT NULL CONSTRAINT ck_topic_station_chapter_position CHECK (position > 0),
    sunnah_chapter_id      integer     CONSTRAINT fk_topic_station_chapter_sunnah REFERENCES sunnah_chapter (pk_id) ON DELETE CASCADE,
    hadith_chapter_id      integer     CONSTRAINT fk_topic_station_chapter_hadith REFERENCES hadith_chapter (pk_id) ON DELETE CASCADE,
    book_chapter_id        integer     CONSTRAINT fk_topic_station_chapter_book REFERENCES book_chapter (pk_id) ON DELETE CASCADE,
    hadeethenc_category_id integer     CONSTRAINT fk_topic_station_chapter_hadeethenc REFERENCES hadeethenc_category (pk_id) ON DELETE CASCADE,
    created_at             timestamptz NOT NULL DEFAULT now(),
    updated_at             timestamptz NOT NULL DEFAULT now(),
    item_from              smallint,
    item_to                smallint,
    CONSTRAINT uk_topic_station_chapter_position UNIQUE (station_id, position),
    CONSTRAINT ck_topic_station_chapter_one CHECK (num_nonnulls(sunnah_chapter_id, hadith_chapter_id, book_chapter_id, hadeethenc_category_id) = 1),
    CONSTRAINT ck_topic_station_chapter_items CHECK (num_nonnulls(item_from, item_to) IN (0, 2)
                                                     AND (item_from IS NULL OR (book_chapter_id IS NOT NULL AND item_from > 0
                                                                                AND item_to >= item_from)))
);
CREATE INDEX ix_topic_station_chapter_sunnah ON topic_station_chapter (sunnah_chapter_id);
CREATE INDEX ix_topic_station_chapter_hadith ON topic_station_chapter (hadith_chapter_id);
CREATE INDEX ix_topic_station_chapter_book ON topic_station_chapter (book_chapter_id);
CREATE INDEX ix_topic_station_chapter_hadeethenc ON topic_station_chapter (hadeethenc_category_id);

-- A passage of the Quran in a subject. kind: CHAPTER, quoted in a chapter of the station; TAFSIR, its explanation in tafsir_id names
-- the subject, or the station. The two are never mixed.
CREATE TABLE topic_ayah (
    pk_id      serial      CONSTRAINT pk_topic_ayah PRIMARY KEY,
    topic_id   smallint    NOT NULL CONSTRAINT fk_topic_ayah_topic REFERENCES topic (pk_id) ON DELETE CASCADE,
    station_id integer     CONSTRAINT fk_topic_ayah_station REFERENCES topic_station (pk_id) ON DELETE CASCADE,
    surah_id   smallint    NOT NULL CONSTRAINT fk_topic_ayah_surah REFERENCES surah (pk_id),
    ayah_from  smallint    NOT NULL,
    ayah_to    smallint    NOT NULL,
    kind       varchar(20) NOT NULL CONSTRAINT ck_topic_ayah_kind CHECK (kind IN ('CHAPTER', 'TAFSIR')),
    tafsir_id  integer     CONSTRAINT fk_topic_ayah_tafsir REFERENCES tafsir (pk_id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_topic_ayah_ayahs CHECK (ayah_from > 0 AND ayah_to >= ayah_from),
    CONSTRAINT ck_topic_ayah_tafsir CHECK ((kind = 'TAFSIR') = (tafsir_id IS NOT NULL)),
    CONSTRAINT uk_topic_ayah UNIQUE NULLS NOT DISTINCT (topic_id, station_id, kind, surah_id, ayah_from, ayah_to)
);
CREATE INDEX ix_topic_ayah_station ON topic_ayah (station_id);
CREATE INDEX ix_topic_ayah_tafsir ON topic_ayah (tafsir_id);

-- A link from a subject, or from one of its stations, to another subject.
CREATE TABLE topic_link (
    pk_id           serial      CONSTRAINT pk_topic_link PRIMARY KEY,
    topic_id        smallint    NOT NULL CONSTRAINT fk_topic_link_topic REFERENCES topic (pk_id) ON DELETE CASCADE,
    station_id      integer     CONSTRAINT fk_topic_link_station REFERENCES topic_station (pk_id) ON DELETE CASCADE,
    linked_topic_id smallint    NOT NULL CONSTRAINT fk_topic_link_linked REFERENCES topic (pk_id) ON DELETE CASCADE,
    position        smallint    NOT NULL CONSTRAINT ck_topic_link_position CHECK (position > 0),
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_topic_link_other CHECK (linked_topic_id <> topic_id),
    CONSTRAINT uk_topic_link UNIQUE NULLS NOT DISTINCT (topic_id, station_id, linked_topic_id)
);
