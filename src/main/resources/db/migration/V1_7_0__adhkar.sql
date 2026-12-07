-- V1_7_0 — the adhkar (F12) from «حصن المسلم من أذكار الكتاب والسنة» by Sa'id ibn Ali ibn Wahf al-Qahtani, and the
-- virtues it states (F29). Approved by the author on 2026-12-08 (tajweed-docs/docs/plan/adhkar-hisn-plan.md §3; the
-- Quran passages' columns as he approved them the same day). The rows are written by V1_7_1__ImportHisnAlMuslim from
-- content/hisn-almuslim/hisn-almuslim.json — the book's text as printed in the official PDF, nothing typed — after
-- its SHA-256 and every count are checked. The book's own notice allows it to be printed and distributed free of
-- charge, without deletion, addition or change. Every column: docs/database/README.md.

-- The book's parts, in its order: -1 its preface, 0 «فضل الذكر», 1 – 132 its chapters.
CREATE TABLE hisn_chapter (
    pk_id      smallint    CONSTRAINT pk_hisn_chapter PRIMARY KEY
                           CONSTRAINT ck_hisn_chapter_number CHECK (pk_id BETWEEN -1 AND 132),
    title      text        NOT NULL,
    page       smallint    NOT NULL CONSTRAINT ck_hisn_chapter_page CHECK (page > 0),
    text       text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- The 267 adhkar, by the book's own numbers. The text keeps the footnote marks as ⟦page:marker⟧ and the Quran passages
-- between ﴿ ﴾ (shown from the Tanzil text — hisn_quran_passage).
CREATE TABLE hisn_item (
    pk_id                smallint    CONSTRAINT pk_hisn_item PRIMARY KEY
                                     CONSTRAINT ck_hisn_item_number CHECK (pk_id BETWEEN 1 AND 267),
    chapter_id           smallint    NOT NULL CONSTRAINT fk_hisn_item_chapter REFERENCES hisn_chapter (pk_id),
    number_in_chapter    smallint,
    page                 smallint    NOT NULL CONSTRAINT ck_hisn_item_page CHECK (page > 0),
    text                 text        NOT NULL,
    repeat_count         smallint    CONSTRAINT ck_hisn_item_repeat CHECK (repeat_count > 1),
    repeat_text          text,
    sunnah_hadith_number varchar(20),
    created_at           timestamptz NOT NULL DEFAULT now(),
    updated_at           timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_hisn_item_in_chapter UNIQUE (chapter_id, number_in_chapter),
    CONSTRAINT ck_hisn_item_repeat_text CHECK ((repeat_count IS NULL) = (repeat_text IS NULL))
);
CREATE INDEX ix_hisn_item_chapter ON hisn_item (chapter_id);

-- The book's footnotes — its takhrij and notes — each under the chapter text or the dhikr that carries its mark.
CREATE TABLE hisn_footnote (
    pk_id      serial      CONSTRAINT pk_hisn_footnote PRIMARY KEY,
    chapter_id smallint    CONSTRAINT fk_hisn_footnote_chapter REFERENCES hisn_chapter (pk_id),
    item_id    smallint    CONSTRAINT fk_hisn_footnote_item REFERENCES hisn_item (pk_id),
    page       smallint    NOT NULL,
    marker     smallint    NOT NULL CONSTRAINT ck_hisn_footnote_marker CHECK (marker > 0),
    text       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_hisn_footnote UNIQUE (page, marker),
    CONSTRAINT ck_hisn_footnote_owner CHECK ((chapter_id IS NULL) <> (item_id IS NULL))
);
CREATE INDEX ix_hisn_footnote_item ON hisn_footnote (item_id);

-- The Quran inside the book: the n-th ﴿ ﴾ passage of a chapter text or a dhikr, shown from the Tanzil text the
-- application ships (AGENTS.md §6.1). word_from / word_to: when the book quotes part of an ayah, the first word of
-- ayah_from and the last word of ayah_to in Tanzil's text (counting the pieces that hold a letter); NULL = the whole ayah.
CREATE TABLE hisn_quran_passage (
    pk_id      serial      CONSTRAINT pk_hisn_quran_passage PRIMARY KEY,
    chapter_id smallint    CONSTRAINT fk_hisn_quran_passage_chapter REFERENCES hisn_chapter (pk_id),
    item_id    smallint    CONSTRAINT fk_hisn_quran_passage_item REFERENCES hisn_item (pk_id),
    occurrence smallint    NOT NULL CONSTRAINT ck_hisn_quran_passage_occurrence CHECK (occurrence > 0),
    surah_id   smallint    NOT NULL CONSTRAINT fk_hisn_quran_passage_surah REFERENCES surah (pk_id),
    ayah_from  smallint    NOT NULL,
    ayah_to    smallint    NOT NULL,
    word_from  smallint    CONSTRAINT ck_hisn_quran_passage_word_from CHECK (word_from > 0),
    word_to    smallint    CONSTRAINT ck_hisn_quran_passage_word_to CHECK (word_to > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_hisn_quran_passage_owner CHECK ((chapter_id IS NULL) <> (item_id IS NULL)),
    CONSTRAINT ck_hisn_quran_passage_ayahs CHECK (ayah_from > 0 AND ayah_to >= ayah_from),
    CONSTRAINT uk_hisn_quran_passage_chapter UNIQUE (chapter_id, occurrence),
    CONSTRAINT uk_hisn_quran_passage_item UNIQUE (item_id, occurrence)
);

-- The virtues the book states (F29), in order; each points at the dhikr or the footnote it comes from — the text is
-- never repeated. FADL_AL_DHIKR: a piece of «فضل الذكر», the text before that footnote's mark.
CREATE TABLE hisn_virtue (
    pk_id       serial      CONSTRAINT pk_hisn_virtue PRIMARY KEY,
    position    smallint    NOT NULL CONSTRAINT uk_hisn_virtue_position UNIQUE,
    kind        varchar(20) NOT NULL
                            CONSTRAINT ck_hisn_virtue_kind CHECK (kind IN ('FADL_AL_DHIKR', 'CHAPTER', 'FOOTNOTE', 'ITEM')),
    item_id     smallint    CONSTRAINT fk_hisn_virtue_item REFERENCES hisn_item (pk_id),
    footnote_id integer     CONSTRAINT fk_hisn_virtue_footnote REFERENCES hisn_footnote (pk_id),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_hisn_virtue_target CHECK ((item_id IS NULL) <> (footnote_id IS NULL))
);
