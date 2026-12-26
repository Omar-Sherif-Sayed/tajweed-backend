-- V1_19_0 — the books of hadith that are not sunnah.com's (F13; approved by the author on 2026-12-27): Malik's Muwatta and
-- the Sunan of al-Darimi first. Apart from the sunnah_* tables, which belong to sunnah.com's sync. The rows are written by
-- HadithBookImport from the private folder NAME_BOOKS_FOLDER: no text of these books is in the repository.

-- A book. narrator: who narrates it from its author, when it is known by its narration (the Muwatta of Yahya al-Laythi).
CREATE TABLE hadith_book (
    pk_id      smallint    CONSTRAINT pk_hadith_book PRIMARY KEY,
    code       varchar(30) NOT NULL CONSTRAINT uk_hadith_book_code UNIQUE,
    title      text        NOT NULL,
    author     text        NOT NULL,
    narrator   text,
    edition    text        NOT NULL,
    source_url text        NOT NULL,
    sha256     char(64)    NOT NULL CONSTRAINT ck_hadith_book_sha256 CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- A «كتاب» of a book («كتاب الصلاة»), in the book's order. number_in_book: as printed; NULL for an introduction.
CREATE TABLE hadith_section (
    pk_id          serial      CONSTRAINT pk_hadith_section PRIMARY KEY,
    book_id        smallint    NOT NULL CONSTRAINT fk_hadith_section_book REFERENCES hadith_book (pk_id),
    position       smallint    NOT NULL CONSTRAINT ck_hadith_section_position CHECK (position > 0),
    number_in_book smallint    CONSTRAINT ck_hadith_section_number CHECK (number_in_book > 0),
    title          text        NOT NULL,
    page           smallint    CONSTRAINT ck_hadith_section_page CHECK (page > 0),
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_hadith_section_position UNIQUE (book_id, position)
);

-- A «باب» of a section, in its order. title: NULL when the section has no chapter heading.
CREATE TABLE hadith_chapter (
    pk_id      serial      CONSTRAINT pk_hadith_chapter PRIMARY KEY,
    section_id integer     NOT NULL CONSTRAINT fk_hadith_chapter_section REFERENCES hadith_section (pk_id),
    position   smallint    NOT NULL CONSTRAINT ck_hadith_chapter_position CHECK (position > 0),
    title      text,
    page       smallint    CONSTRAINT ck_hadith_chapter_page CHECK (page > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_hadith_chapter_position UNIQUE (section_id, position)
);

-- A hadith, or a saying the book gives between them, as printed. number_in_book: a text, some are «1224 م»; NULL for a text
-- the edition does not number. The Quran passages stand between ﴿ ﴾ (shown from the Tanzil text — hadith_quran_passage).
CREATE TABLE hadith_item (
    pk_id          serial      CONSTRAINT pk_hadith_item PRIMARY KEY,
    chapter_id     integer     NOT NULL CONSTRAINT fk_hadith_item_chapter REFERENCES hadith_chapter (pk_id),
    position       smallint    NOT NULL CONSTRAINT ck_hadith_item_position CHECK (position > 0),
    number_in_book varchar(20),
    text           text        NOT NULL,
    page           smallint    CONSTRAINT ck_hadith_item_page CHECK (page > 0),
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_hadith_item_position UNIQUE (chapter_id, position)
);

-- The Quran inside the hadiths: the n-th ﴿ ﴾ of an item, as in dua_quran_passage.
CREATE TABLE hadith_quran_passage (
    pk_id      serial      CONSTRAINT pk_hadith_quran_passage PRIMARY KEY,
    item_id    integer     NOT NULL CONSTRAINT fk_hadith_quran_passage_item REFERENCES hadith_item (pk_id),
    occurrence smallint    NOT NULL CONSTRAINT ck_hadith_quran_passage_occurrence CHECK (occurrence > 0),
    surah_id   smallint    NOT NULL CONSTRAINT fk_hadith_quran_passage_surah REFERENCES surah (pk_id),
    ayah_from  smallint    NOT NULL,
    ayah_to    smallint    NOT NULL,
    word_from  smallint    CONSTRAINT ck_hadith_quran_passage_word_from CHECK (word_from > 0),
    word_to    smallint    CONSTRAINT ck_hadith_quran_passage_word_to CHECK (word_to > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_hadith_quran_passage_ayahs CHECK (ayah_from > 0 AND ayah_to >= ayah_from),
    CONSTRAINT uk_hadith_quran_passage_item UNIQUE (item_id, occurrence)
);
