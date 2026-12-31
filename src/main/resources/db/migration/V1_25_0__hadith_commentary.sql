-- V1_25_0 — the scholars' commentaries on the books of hadith (F13; the three tables approved by the author on 2026-12-31). Filled when
-- the application starts by HadithCommentaryImport from the private folder; no line of their text is in the repository.

-- A commentary on one collection: Ibn Hajar's on al-Bukhari, al-Nawawi's on Muslim. sha256: of the file it was read from.
CREATE TABLE hadith_commentary (
    pk_id         smallint     CONSTRAINT pk_hadith_commentary PRIMARY KEY,
    code          varchar(40)  NOT NULL CONSTRAINT uk_hadith_commentary_code UNIQUE,
    collection_id integer      NOT NULL CONSTRAINT fk_hadith_commentary_collection REFERENCES sunnah_collection ON DELETE CASCADE,
    title         text         NOT NULL,
    author        text         NOT NULL,
    author_died   smallint     NOT NULL CONSTRAINT ck_hadith_commentary_author_died CHECK (author_died > 0),
    edition       text         NOT NULL,
    source_url    text         NOT NULL,
    sha256        varchar(64)  NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX ix_hadith_commentary_collection ON hadith_commentary (collection_id);

-- A passage, in the book's order. number_in_book: the hadith's number as the book prints it; null for what it says of a whole chapter.
CREATE TABLE hadith_commentary_passage (
    pk_id          serial      CONSTRAINT pk_hadith_commentary_passage PRIMARY KEY,
    commentary_id  smallint    NOT NULL CONSTRAINT fk_hadith_commentary_passage_commentary REFERENCES hadith_commentary ON DELETE CASCADE,
    position       integer     NOT NULL CONSTRAINT ck_hadith_commentary_passage_position CHECK (position > 0),
    number_in_book integer,
    volume         smallint    NOT NULL,
    page           smallint    NOT NULL,
    text           text        NOT NULL CONSTRAINT ck_hadith_commentary_passage_text CHECK (text <> ''),
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_hadith_commentary_passage UNIQUE (commentary_id, position)
);

-- The hadiths a passage explains: one passage may explain several, and a hadith may have several passages.
CREATE TABLE hadith_commentary_link (
    passage_id integer NOT NULL CONSTRAINT fk_hadith_commentary_link_passage REFERENCES hadith_commentary_passage ON DELETE CASCADE,
    hadith_id  integer NOT NULL CONSTRAINT fk_hadith_commentary_link_hadith REFERENCES sunnah_hadith ON DELETE CASCADE,
    CONSTRAINT pk_hadith_commentary_link PRIMARY KEY (passage_id, hadith_id)
);

CREATE INDEX ix_hadith_commentary_link_hadith ON hadith_commentary_link (hadith_id);
