-- V1_14_0 — the duas (F23) and the ruqyah (F38): «الدعاء من الكتاب والسنة» and «العلاج بالرقى من الكتاب والسنة», both by
-- Sa'id ibn Ali ibn Wahf al-Qahtani. Approved by the author on 2026-12-26 (tajweed-docs/docs/plan/duas-ruqyah-plan.md
-- §4). The rows are written by V1_14_1__ImportDuas from content/duas/*.json — the text of the printed editions, nothing
-- typed — after each file's SHA-256 and every count are checked. The author's notice allows his books to be printed and
-- distributed free of charge, without deletion, addition or change. Every column: docs/database/README.md.

-- The books. sha256: of the content file its rows came from.
CREATE TABLE dua_book (
    pk_id      smallint    CONSTRAINT pk_dua_book PRIMARY KEY,
    code       varchar(30) NOT NULL CONSTRAINT uk_dua_book_code UNIQUE,
    kind       varchar(10) NOT NULL CONSTRAINT ck_dua_book_kind CHECK (kind IN ('DUA', 'RUQYAH')),
    title      text        NOT NULL,
    author     text        NOT NULL,
    edition    text        NOT NULL,
    source_url text        NOT NULL,
    sha256     char(64)    NOT NULL CONSTRAINT ck_dua_book_sha256 CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- A book's chapters, in its order. text: a chapter that is prose (the preface, the virtue of dua), a line per paragraph,
-- or only the mark of a footnote that stands on the chapter's title.
CREATE TABLE dua_chapter (
    pk_id      serial      CONSTRAINT pk_dua_chapter PRIMARY KEY,
    book_id    smallint    NOT NULL CONSTRAINT fk_dua_chapter_book REFERENCES dua_book (pk_id),
    position   smallint    NOT NULL CONSTRAINT ck_dua_chapter_position CHECK (position > 0),
    title      text        NOT NULL,
    text       text,
    page       smallint    NOT NULL CONSTRAINT ck_dua_chapter_page CHECK (page > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_dua_chapter_position UNIQUE (book_id, position)
);

-- What a chapter holds, in order: a dua, a numbered point, or a paragraph between them (number_in_book NULL). A text that
-- starts with § is a heading of the book inside the chapter. The footnote marks are ⟦page:position⟧, the Quran passages
-- between ﴿ ﴾ (shown from the Tanzil text — dua_quran_passage).
CREATE TABLE dua_item (
    pk_id          serial      CONSTRAINT pk_dua_item PRIMARY KEY,
    chapter_id     integer     NOT NULL CONSTRAINT fk_dua_item_chapter REFERENCES dua_chapter (pk_id),
    position       smallint    NOT NULL CONSTRAINT ck_dua_item_position CHECK (position > 0),
    number_in_book smallint    CONSTRAINT ck_dua_item_number CHECK (number_in_book > 0),
    text           text        NOT NULL,
    repeat_count   smallint    CONSTRAINT ck_dua_item_repeat CHECK (repeat_count > 1),
    repeat_text    text,
    page           smallint    NOT NULL CONSTRAINT ck_dua_item_page CHECK (page > 0),
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_dua_item_position UNIQUE (chapter_id, position),
    CONSTRAINT ck_dua_item_repeat_text CHECK ((repeat_count IS NULL) = (repeat_text IS NULL))
);

-- The books' footnotes — the takhrij, the grades and the notes — each under the chapter or the item that carries its
-- mark. position: its number on its page.
CREATE TABLE dua_footnote (
    pk_id      serial      CONSTRAINT pk_dua_footnote PRIMARY KEY,
    chapter_id integer     CONSTRAINT fk_dua_footnote_chapter REFERENCES dua_chapter (pk_id),
    item_id    integer     CONSTRAINT fk_dua_footnote_item REFERENCES dua_item (pk_id),
    position   smallint    NOT NULL CONSTRAINT ck_dua_footnote_position CHECK (position > 0),
    text       text        NOT NULL,
    page       smallint    NOT NULL CONSTRAINT ck_dua_footnote_page CHECK (page > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_dua_footnote_owner CHECK ((chapter_id IS NULL) <> (item_id IS NULL))
);
CREATE INDEX ix_dua_footnote_chapter ON dua_footnote (chapter_id);
CREATE INDEX ix_dua_footnote_item ON dua_footnote (item_id);

-- The Quran inside the books: the n-th ﴿ ﴾ of a chapter's text or of an item, as in hisn_quran_passage. word_from /
-- word_to: when part of an ayah is quoted, the first word of ayah_from and the last of ayah_to in Tanzil's Uthmani text
-- (counting the pieces that hold a letter); NULL = the whole ayah.
CREATE TABLE dua_quran_passage (
    pk_id      serial      CONSTRAINT pk_dua_quran_passage PRIMARY KEY,
    chapter_id integer     CONSTRAINT fk_dua_quran_passage_chapter REFERENCES dua_chapter (pk_id),
    item_id    integer     CONSTRAINT fk_dua_quran_passage_item REFERENCES dua_item (pk_id),
    occurrence smallint    NOT NULL CONSTRAINT ck_dua_quran_passage_occurrence CHECK (occurrence > 0),
    surah_id   smallint    NOT NULL CONSTRAINT fk_dua_quran_passage_surah REFERENCES surah (pk_id),
    ayah_from  smallint    NOT NULL,
    ayah_to    smallint    NOT NULL,
    word_from  smallint    CONSTRAINT ck_dua_quran_passage_word_from CHECK (word_from > 0),
    word_to    smallint    CONSTRAINT ck_dua_quran_passage_word_to CHECK (word_to > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_dua_quran_passage_owner CHECK ((chapter_id IS NULL) <> (item_id IS NULL)),
    CONSTRAINT ck_dua_quran_passage_ayahs CHECK (ayah_from > 0 AND ayah_to >= ayah_from),
    CONSTRAINT uk_dua_quran_passage_chapter UNIQUE (chapter_id, occurrence),
    CONSTRAINT uk_dua_quran_passage_item UNIQUE (item_id, occurrence)
);
