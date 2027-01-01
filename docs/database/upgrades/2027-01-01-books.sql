-- Brings a database made before 2027-01-01 (or a copy of one) to the names and the migrations of that day: the books' tables are named after what
-- they hold, and Flyway's 34 versioned migrations are 19 (tajweed-docs/docs/plan/book-tables-plan.md). Names only: no row is added, changed or
-- removed but those of Flyway's own history. All or nothing. Run it once, with the backend stopped:
--   docker exec -i tajweed-postgres psql -U tajweed -d tajweed -v ON_ERROR_STOP=1 -1 < docs/database/upgrades/2027-01-01-books.sql

-- It is meant for a database that stands at the last of the earlier migrations, and for no other.
DO $$ BEGIN
    IF (SELECT count(*) FROM flyway_schema_history WHERE version = '1.25.0' AND success) <> 1 OR to_regclass('dua_book') IS NULL THEN
        RAISE EXCEPTION 'This database does not stand at 1.25.0 of the earlier migrations';
    END IF;
END $$;

-- The tables
ALTER TABLE dua_book RENAME TO book;
ALTER TABLE dua_chapter RENAME TO book_chapter;
ALTER TABLE dua_item RENAME TO book_item;
ALTER TABLE dua_footnote RENAME TO book_footnote;
ALTER TABLE dua_quran_passage RENAME TO book_quran_passage;
ALTER TABLE dua_name RENAME TO book_name_of_allah;

-- The columns
ALTER TABLE life_book RENAME COLUMN dua_book_id TO book_id;
ALTER TABLE life_chapter RENAME COLUMN dua_chapter_id TO book_chapter_id;
ALTER TABLE topic_station_chapter RENAME COLUMN dua_chapter_id TO book_chapter_id;

-- The keys, the rules and the «not null»
ALTER TABLE book RENAME CONSTRAINT ck_dua_book_kind TO ck_book_kind;
ALTER TABLE book RENAME CONSTRAINT ck_dua_book_sha256 TO ck_book_sha256;
ALTER TABLE book RENAME CONSTRAINT dua_book_author_not_null TO book_author_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_code_not_null TO book_code_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_created_at_not_null TO book_created_at_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_edition_not_null TO book_edition_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_kind_not_null TO book_kind_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_pk_id_not_null TO book_pk_id_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_sha256_not_null TO book_sha256_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_source_url_not_null TO book_source_url_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_title_not_null TO book_title_not_null;
ALTER TABLE book RENAME CONSTRAINT dua_book_updated_at_not_null TO book_updated_at_not_null;
ALTER TABLE book RENAME CONSTRAINT pk_dua_book TO pk_book;
ALTER TABLE book RENAME CONSTRAINT uk_dua_book_code TO uk_book_code;
ALTER TABLE book_chapter RENAME CONSTRAINT ck_dua_chapter_page TO ck_book_chapter_page;
ALTER TABLE book_chapter RENAME CONSTRAINT ck_dua_chapter_position TO ck_book_chapter_position;
ALTER TABLE book_chapter RENAME CONSTRAINT dua_chapter_book_id_not_null TO book_chapter_book_id_not_null;
ALTER TABLE book_chapter RENAME CONSTRAINT dua_chapter_created_at_not_null TO book_chapter_created_at_not_null;
ALTER TABLE book_chapter RENAME CONSTRAINT dua_chapter_pk_id_not_null TO book_chapter_pk_id_not_null;
ALTER TABLE book_chapter RENAME CONSTRAINT dua_chapter_position_not_null TO book_chapter_position_not_null;
ALTER TABLE book_chapter RENAME CONSTRAINT dua_chapter_title_not_null TO book_chapter_title_not_null;
ALTER TABLE book_chapter RENAME CONSTRAINT dua_chapter_updated_at_not_null TO book_chapter_updated_at_not_null;
ALTER TABLE book_chapter RENAME CONSTRAINT fk_dua_chapter_book TO fk_book_chapter_book;
ALTER TABLE book_chapter RENAME CONSTRAINT pk_dua_chapter TO pk_book_chapter;
ALTER TABLE book_chapter RENAME CONSTRAINT uk_dua_chapter_position TO uk_book_chapter_position;
ALTER TABLE book_footnote RENAME CONSTRAINT ck_dua_footnote_owner TO ck_book_footnote_owner;
ALTER TABLE book_footnote RENAME CONSTRAINT ck_dua_footnote_page TO ck_book_footnote_page;
ALTER TABLE book_footnote RENAME CONSTRAINT ck_dua_footnote_position TO ck_book_footnote_position;
ALTER TABLE book_footnote RENAME CONSTRAINT dua_footnote_created_at_not_null TO book_footnote_created_at_not_null;
ALTER TABLE book_footnote RENAME CONSTRAINT dua_footnote_page_not_null TO book_footnote_page_not_null;
ALTER TABLE book_footnote RENAME CONSTRAINT dua_footnote_pk_id_not_null TO book_footnote_pk_id_not_null;
ALTER TABLE book_footnote RENAME CONSTRAINT dua_footnote_position_not_null TO book_footnote_position_not_null;
ALTER TABLE book_footnote RENAME CONSTRAINT dua_footnote_text_not_null TO book_footnote_text_not_null;
ALTER TABLE book_footnote RENAME CONSTRAINT dua_footnote_updated_at_not_null TO book_footnote_updated_at_not_null;
ALTER TABLE book_footnote RENAME CONSTRAINT fk_dua_footnote_chapter TO fk_book_footnote_chapter;
ALTER TABLE book_footnote RENAME CONSTRAINT fk_dua_footnote_item TO fk_book_footnote_item;
ALTER TABLE book_footnote RENAME CONSTRAINT pk_dua_footnote TO pk_book_footnote;
ALTER TABLE book_item RENAME CONSTRAINT ck_dua_item_number TO ck_book_item_number;
ALTER TABLE book_item RENAME CONSTRAINT ck_dua_item_page TO ck_book_item_page;
ALTER TABLE book_item RENAME CONSTRAINT ck_dua_item_position TO ck_book_item_position;
ALTER TABLE book_item RENAME CONSTRAINT ck_dua_item_repeat TO ck_book_item_repeat;
ALTER TABLE book_item RENAME CONSTRAINT ck_dua_item_repeat_text TO ck_book_item_repeat_text;
ALTER TABLE book_item RENAME CONSTRAINT dua_item_chapter_id_not_null TO book_item_chapter_id_not_null;
ALTER TABLE book_item RENAME CONSTRAINT dua_item_created_at_not_null TO book_item_created_at_not_null;
ALTER TABLE book_item RENAME CONSTRAINT dua_item_pk_id_not_null TO book_item_pk_id_not_null;
ALTER TABLE book_item RENAME CONSTRAINT dua_item_position_not_null TO book_item_position_not_null;
ALTER TABLE book_item RENAME CONSTRAINT dua_item_text_not_null TO book_item_text_not_null;
ALTER TABLE book_item RENAME CONSTRAINT dua_item_updated_at_not_null TO book_item_updated_at_not_null;
ALTER TABLE book_item RENAME CONSTRAINT fk_dua_item_chapter TO fk_book_item_chapter;
ALTER TABLE book_item RENAME CONSTRAINT pk_dua_item TO pk_book_item;
ALTER TABLE book_item RENAME CONSTRAINT uk_dua_item_position TO uk_book_item_position;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT ck_dua_name_number TO ck_book_name_of_allah_number;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT dua_name_book_id_not_null TO book_name_of_allah_book_id_not_null;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT dua_name_chapter_id_not_null TO book_name_of_allah_chapter_id_not_null;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT dua_name_created_at_not_null TO book_name_of_allah_created_at_not_null;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT dua_name_name_not_null TO book_name_of_allah_name_not_null;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT dua_name_number_not_null TO book_name_of_allah_number_not_null;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT dua_name_pk_id_not_null TO book_name_of_allah_pk_id_not_null;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT dua_name_updated_at_not_null TO book_name_of_allah_updated_at_not_null;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT fk_dua_name_book TO fk_book_name_of_allah_book;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT fk_dua_name_chapter TO fk_book_name_of_allah_chapter;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT pk_dua_name TO pk_book_name_of_allah;
ALTER TABLE book_name_of_allah RENAME CONSTRAINT uk_dua_name_number TO uk_book_name_of_allah_number;
ALTER TABLE book_quran_passage RENAME CONSTRAINT ck_dua_quran_passage_ayahs TO ck_book_quran_passage_ayahs;
ALTER TABLE book_quran_passage RENAME CONSTRAINT ck_dua_quran_passage_occurrence TO ck_book_quran_passage_occurrence;
ALTER TABLE book_quran_passage RENAME CONSTRAINT ck_dua_quran_passage_owner TO ck_book_quran_passage_owner;
ALTER TABLE book_quran_passage RENAME CONSTRAINT ck_dua_quran_passage_word_from TO ck_book_quran_passage_word_from;
ALTER TABLE book_quran_passage RENAME CONSTRAINT ck_dua_quran_passage_word_to TO ck_book_quran_passage_word_to;
ALTER TABLE book_quran_passage RENAME CONSTRAINT dua_quran_passage_ayah_from_not_null TO book_quran_passage_ayah_from_not_null;
ALTER TABLE book_quran_passage RENAME CONSTRAINT dua_quran_passage_ayah_to_not_null TO book_quran_passage_ayah_to_not_null;
ALTER TABLE book_quran_passage RENAME CONSTRAINT dua_quran_passage_created_at_not_null TO book_quran_passage_created_at_not_null;
ALTER TABLE book_quran_passage RENAME CONSTRAINT dua_quran_passage_occurrence_not_null TO book_quran_passage_occurrence_not_null;
ALTER TABLE book_quran_passage RENAME CONSTRAINT dua_quran_passage_pk_id_not_null TO book_quran_passage_pk_id_not_null;
ALTER TABLE book_quran_passage RENAME CONSTRAINT dua_quran_passage_surah_id_not_null TO book_quran_passage_surah_id_not_null;
ALTER TABLE book_quran_passage RENAME CONSTRAINT dua_quran_passage_updated_at_not_null TO book_quran_passage_updated_at_not_null;
ALTER TABLE book_quran_passage RENAME CONSTRAINT fk_dua_quran_passage_chapter TO fk_book_quran_passage_chapter;
ALTER TABLE book_quran_passage RENAME CONSTRAINT fk_dua_quran_passage_item TO fk_book_quran_passage_item;
ALTER TABLE book_quran_passage RENAME CONSTRAINT fk_dua_quran_passage_surah TO fk_book_quran_passage_surah;
ALTER TABLE book_quran_passage RENAME CONSTRAINT pk_dua_quran_passage TO pk_book_quran_passage;
ALTER TABLE book_quran_passage RENAME CONSTRAINT uk_dua_quran_passage_chapter TO uk_book_quran_passage_chapter;
ALTER TABLE book_quran_passage RENAME CONSTRAINT uk_dua_quran_passage_item TO uk_book_quran_passage_item;
ALTER TABLE life_book RENAME CONSTRAINT fk_life_book_dua TO fk_life_book_book;
ALTER TABLE life_chapter RENAME CONSTRAINT fk_life_chapter_dua TO fk_life_chapter_book;
ALTER TABLE topic_station_chapter RENAME CONSTRAINT fk_topic_station_chapter_dua TO fk_topic_station_chapter_book;

-- The indexes
ALTER INDEX ix_dua_footnote_chapter RENAME TO ix_book_footnote_chapter;
ALTER INDEX ix_dua_footnote_item RENAME TO ix_book_footnote_item;
ALTER INDEX ix_dua_name_chapter RENAME TO ix_book_name_of_allah_chapter;
ALTER INDEX ix_life_book_dua RENAME TO ix_life_book_book;
ALTER INDEX ix_life_chapter_dua RENAME TO ix_life_chapter_book;
ALTER INDEX ix_topic_station_chapter_dua RENAME TO ix_topic_station_chapter_book;

-- The sequences
ALTER SEQUENCE dua_chapter_pk_id_seq RENAME TO book_chapter_pk_id_seq;
ALTER SEQUENCE dua_footnote_pk_id_seq RENAME TO book_footnote_pk_id_seq;
ALTER SEQUENCE dua_item_pk_id_seq RENAME TO book_item_pk_id_seq;
ALTER SEQUENCE dua_name_pk_id_seq RENAME TO book_name_of_allah_pk_id_seq;
ALTER SEQUENCE dua_quran_passage_pk_id_seq RENAME TO book_quran_passage_pk_id_seq;

-- Flyway's history: as a new database writes it
DELETE FROM flyway_schema_history;
INSERT INTO flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) VALUES
    (1, '1.0.0', 'quran', 'SQL', 'V1_0_0__quran.sql', '1288658240', 'tajweed', now(), 0, true),
    (2, '1.0.1', 'ImportQuranText', 'JDBC', 'db.migration.V1_0_1__ImportQuranText', NULL, 'tajweed', now(), 0, true),
    (3, '1.0.2', 'ImportQuranSearchText', 'JDBC', 'db.migration.V1_0_2__ImportQuranSearchText', NULL, 'tajweed', now(), 0, true),
    (4, '1.0.3', 'ImportMushafLines', 'JDBC', 'db.migration.V1_0_3__ImportMushafLines', NULL, 'tajweed', now(), 0, true),
    (5, '1.1.0', 'reciter', 'SQL', 'V1_1_0__reciter.sql', '-1989876147', 'tajweed', now(), 0, true),
    (6, '1.2.0', 'radio', 'SQL', 'V1_2_0__radio.sql', '1588596720', 'tajweed', now(), 0, true),
    (7, '1.3.0', 'hadith', 'SQL', 'V1_3_0__hadith.sql', '351566603', 'tajweed', now(), 0, true),
    (8, '1.4.0', 'tafsir and translation', 'SQL', 'V1_4_0__tafsir_and_translation.sql', '1502467323', 'tajweed', now(), 0, true),
    (9, '1.5.0', 'mosque', 'SQL', 'V1_5_0__mosque.sql', '162365341', 'tajweed', now(), 0, true),
    (10, '1.6.0', 'sunnah com', 'SQL', 'V1_6_0__sunnah_com.sql', '-1385941370', 'tajweed', now(), 0, true),
    (11, '1.7.0', 'adhkar', 'SQL', 'V1_7_0__adhkar.sql', '-1280694896', 'tajweed', now(), 0, true),
    (12, '1.7.1', 'ImportHisnAlMuslim', 'JDBC', 'db.migration.V1_7_1__ImportHisnAlMuslim', NULL, 'tajweed', now(), 0, true),
    (13, '1.8.0', 'dictionary', 'SQL', 'V1_8_0__dictionary.sql', '2077330161', 'tajweed', now(), 0, true),
    (14, '1.9.0', 'books', 'SQL', 'V1_9_0__books.sql', '-892696282', 'tajweed', now(), 0, true),
    (15, '1.9.1', 'ImportDuas', 'JDBC', 'db.migration.V1_9_1__ImportDuas', NULL, 'tajweed', now(), 0, true),
    (16, '1.9.2', 'ImportNames', 'JDBC', 'db.migration.V1_9_2__ImportNames', NULL, 'tajweed', now(), 0, true),
    (17, '1.10.0', 'hadith books', 'SQL', 'V1_10_0__hadith_books.sql', '777430131', 'tajweed', now(), 0, true),
    (18, '1.11.0', 'topics', 'SQL', 'V1_11_0__topics.sql', '1913122964', 'tajweed', now(), 0, true),
    (19, '1.12.0', 'lives', 'SQL', 'V1_12_0__lives.sql', '849386188', 'tajweed', now(), 0, true),
    (20, NULL, '01 Reciters', 'JDBC', 'db.migration.R__01_Reciters', '658314549', 'tajweed', now(), 0, true),
    (21, NULL, '02 Radios', 'JDBC', 'db.migration.R__02_Radios', '658314549', 'tajweed', now(), 0, true);
