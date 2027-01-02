-- V1_13_0 — who learnt from whom among the lives, «شجرة العلماء» (approved by the author on 2027-01-02). The rows are written by LifeImport
-- from content/reviewed/teachers.json, which holds the places of the sentences only, and can be written again at any time.

-- A link between two lives, with the sentence of the book that states it. manner: STUDIED (he read with him or took from him) or NARRATED
-- (he narrated from him). quote: the words of the book, cut from its item at import. One link may be stated by several books.
CREATE TABLE life_teacher (
    pk_id      serial      CONSTRAINT pk_life_teacher PRIMARY KEY,
    student_id smallint    NOT NULL CONSTRAINT fk_life_teacher_student REFERENCES life (pk_id) ON DELETE CASCADE,
    teacher_id smallint    NOT NULL CONSTRAINT fk_life_teacher_teacher REFERENCES life (pk_id) ON DELETE CASCADE,
    manner     varchar(20) NOT NULL CONSTRAINT ck_life_teacher_manner CHECK (manner IN ('STUDIED', 'NARRATED')),
    book_id    smallint    NOT NULL CONSTRAINT fk_life_teacher_book REFERENCES book (pk_id) ON DELETE CASCADE,
    chapter    smallint    NOT NULL CONSTRAINT ck_life_teacher_chapter CHECK (chapter > 0),
    item       smallint    NOT NULL CONSTRAINT ck_life_teacher_item CHECK (item > 0),
    quote      text        NOT NULL CONSTRAINT ck_life_teacher_quote CHECK (quote <> ''),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_life_teacher_other CHECK (teacher_id <> student_id),
    CONSTRAINT uk_life_teacher UNIQUE (student_id, teacher_id, manner, book_id, chapter, item)
);
CREATE INDEX ix_life_teacher_teacher ON life_teacher (teacher_id);
CREATE INDEX ix_life_teacher_book ON life_teacher (book_id);
