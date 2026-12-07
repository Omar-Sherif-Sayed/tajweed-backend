-- V1_6_0 — sunnah.com's hadith collections (F13), filled at run time by SunnahComSync, never by a migration.
-- The author approved the tables on 2026-12-07 (tajweed-docs/docs/plan/sunnah-com-plan.md §3). sunnah.com's terms
-- (2026-12-07) require our own copy, refreshed at least monthly; their texts live in the database only, never in a
-- repository (the same rule as HadeethEnc). The texts are kept exactly as received. Every column: docs/database/README.md.

-- A sync that stopped at a provider's daily limit is PAUSED, not FAILED: it goes on the next day from where it stopped.
ALTER TABLE content_sync DROP CONSTRAINT ck_content_sync_status;
ALTER TABLE content_sync ADD CONSTRAINT ck_content_sync_status CHECK (status IN ('RUNNING', 'OK', 'FAILED', 'PAUSED'));

CREATE TABLE sunnah_collection (
    pk_id                  serial      CONSTRAINT pk_sunnah_collection PRIMARY KEY,
    name                   varchar(40) NOT NULL CONSTRAINT uk_sunnah_collection_name UNIQUE,
    position               integer     NOT NULL,
    has_books              boolean     NOT NULL,
    has_chapters           boolean     NOT NULL,
    total_hadith           integer,
    total_available_hadith integer,
    fetched_at             timestamptz,
    created_at             timestamptz NOT NULL DEFAULT now(),
    updated_at             timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE sunnah_collection_text (
    pk_id         serial      CONSTRAINT pk_sunnah_collection_text PRIMARY KEY,
    collection_id integer     NOT NULL CONSTRAINT fk_sunnah_collection_text_collection REFERENCES sunnah_collection (pk_id)
                                       ON DELETE CASCADE,
    language      varchar(5)  NOT NULL,
    title         text        NOT NULL,
    short_intro   text,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_sunnah_collection_text UNIQUE (collection_id, language)
);

CREATE TABLE sunnah_book (
    pk_id               serial      CONSTRAINT pk_sunnah_book PRIMARY KEY,
    collection_id       integer     NOT NULL CONSTRAINT fk_sunnah_book_collection REFERENCES sunnah_collection (pk_id)
                                             ON DELETE CASCADE,
    book_number         varchar(20) NOT NULL,
    position            integer     NOT NULL,
    hadith_start_number integer,
    hadith_end_number   integer,
    number_of_hadith    integer,
    fetched_at          timestamptz,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_sunnah_book UNIQUE (collection_id, book_number)
);

CREATE TABLE sunnah_book_text (
    pk_id      serial      CONSTRAINT pk_sunnah_book_text PRIMARY KEY,
    book_id    integer     NOT NULL CONSTRAINT fk_sunnah_book_text_book REFERENCES sunnah_book (pk_id) ON DELETE CASCADE,
    language   varchar(5)  NOT NULL,
    name       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_sunnah_book_text UNIQUE (book_id, language)
);

CREATE TABLE sunnah_chapter (
    pk_id       serial      CONSTRAINT pk_sunnah_chapter PRIMARY KEY,
    book_id     integer     NOT NULL CONSTRAINT fk_sunnah_chapter_book REFERENCES sunnah_book (pk_id) ON DELETE CASCADE,
    chapter_key varchar(20) NOT NULL,
    position    integer     NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_sunnah_chapter UNIQUE (book_id, chapter_key)
);

CREATE TABLE sunnah_chapter_text (
    pk_id          serial      CONSTRAINT pk_sunnah_chapter_text PRIMARY KEY,
    chapter_id     integer     NOT NULL CONSTRAINT fk_sunnah_chapter_text_chapter REFERENCES sunnah_chapter (pk_id)
                                        ON DELETE CASCADE,
    language       varchar(5)  NOT NULL,
    chapter_number varchar(20),
    chapter_title  text,
    intro          text,
    ending         text,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_sunnah_chapter_text UNIQUE (chapter_id, language)
);

-- A hadith's number is unique inside its book: some collections (Malik's Muwatta) number every book from 1.
CREATE TABLE sunnah_hadith (
    pk_id         serial      CONSTRAINT pk_sunnah_hadith PRIMARY KEY,
    collection_id integer     NOT NULL CONSTRAINT fk_sunnah_hadith_collection REFERENCES sunnah_collection (pk_id)
                                       ON DELETE CASCADE,
    book_id       integer     NOT NULL CONSTRAINT fk_sunnah_hadith_book REFERENCES sunnah_book (pk_id) ON DELETE CASCADE,
    chapter_id    integer     CONSTRAINT fk_sunnah_hadith_chapter REFERENCES sunnah_chapter (pk_id) ON DELETE SET NULL,
    hadith_number varchar(20) NOT NULL,
    position      integer     NOT NULL,
    fetched_at    timestamptz NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_sunnah_hadith UNIQUE (book_id, hadith_number)
);
CREATE INDEX ix_sunnah_hadith_collection ON sunnah_hadith (collection_id);
CREATE INDEX ix_sunnah_hadith_chapter ON sunnah_hadith (chapter_id);

-- One row per hadith and language, as received. urn is sunnah.com's own id of that text (its page: sunnah.com/urn/{urn}).
CREATE TABLE sunnah_hadith_text (
    pk_id          serial      CONSTRAINT pk_sunnah_hadith_text PRIMARY KEY,
    hadith_id      integer     NOT NULL CONSTRAINT fk_sunnah_hadith_text_hadith REFERENCES sunnah_hadith (pk_id)
                                        ON DELETE CASCADE,
    language       varchar(5)  NOT NULL,
    urn            integer,
    chapter_number varchar(20),
    chapter_title  text,
    body           text        NOT NULL,
    sha256         varchar(64) NOT NULL,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_sunnah_hadith_text UNIQUE (hadith_id, language)
);
CREATE INDEX ix_sunnah_hadith_text_urn ON sunnah_hadith_text (urn);

-- Every grade of a text, in the order received, each with the scholar who gave it — never one chosen by us (F13).
CREATE TABLE sunnah_hadith_grade (
    pk_id          serial      CONSTRAINT pk_sunnah_hadith_grade PRIMARY KEY,
    hadith_text_id integer     NOT NULL CONSTRAINT fk_sunnah_hadith_grade_text REFERENCES sunnah_hadith_text (pk_id)
                                        ON DELETE CASCADE,
    position       smallint    NOT NULL,
    graded_by      text,
    grade          text        NOT NULL,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_sunnah_hadith_grade UNIQUE (hadith_text_id, position)
);
