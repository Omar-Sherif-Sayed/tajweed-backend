# Database — tables, their columns and where every value comes from

PostgreSQL 18. The schema is made only by Flyway migrations (`src/main/resources/db/migration`); Hibernate checks
that the entities match (`ddl-auto=validate`). Conventions (`AGENTS.md` §9): primary key `pk_id`, the audit columns
`created_at` / `updated_at`, every constraint named (`pk_`, `fk_`, `uk_`, `ck_`, index `ix_`), an applied migration is
never edited.

The tables of a new module are written here first, for the author's approval (`AGENTS.md` §1). The `quran` module's
tables were designed on 2026-11-21 after the author's instruction «Start doing everything related to the backend
project»; **no database outside a developer's machine and the tests has them yet**, so any change he asks for is still
a simple edit of these migrations.

## Migrations

**Squashed on 2026-12-01, before the first deployment** (the author's decision —
`tajweed-docs/docs/plan/review-2026-12-01.md` §3): one SQL file per module, the same statements as before; the Quran
imports versioned; the reciter and radio catalogues repeatable. The schema was compared object by object with the one
the 20 earlier migrations made — identical (165 objects) — and every imported table row by row — identical, except the
radio stations of the reciters added on 2026-12-01, now linked to them (the radio import had run before they existed).

| Version | File | What |
| --- | --- | --- |
| 1.0.0 | `V1_0_0__quran.sql` | `content_source`, `surah`, `ayah`, `ayah_search_text`, `mushaf_line`, `qf_mushaf_word` |
| 1.0.1 | `db/migration/V1_0_1__ImportQuranText.java` | the Quran text and metadata, after every file's SHA-256 and every count |
| 1.0.2 | `db/migration/V1_0_2__ImportQuranSearchText.java` | Tanzil «Simple» and «Simple (Clean)», after their SHA-256 and the order of the 6,236 ayahs |
| 1.0.3 | `db/migration/V1_0_3__ImportMushafLines.java` | the printed lines, after the DigitalKhatt file's SHA-256 and every line matched to the Tanzil words |
| 1.1.0 | `V1_1_0__reciter.sql` | the reciter module's tables, `audio_source_check` and `shedlock` |
| 1.2.0 | `V1_2_0__radio.sql` | `radio_station`, `radio_stream`, `radio_stream_check` |
| 1.3.0 | `V1_3_0__hadith.sql` | `content_sync` and HadeethEnc's tables — filled at run time |
| 1.4.0 | `V1_4_0__tafsir_and_translation.sql` | the tafsirs and the translations of the meanings — filled at run time |
| 1.5.0 | `V1_5_0__mosque.sql` | `osm_mosque_cell`, `osm_mosque` — filled at run time |
| 1.6.0 | `V1_6_0__sunnah_com.sql` | sunnah.com's nine tables; `content_sync` may be `PAUSED` — filled at run time (2026-12-07) |
| 1.7.0 | `V1_7_0__adhkar.sql` | «حصن المسلم»: `hisn_chapter`, `hisn_item`, `hisn_footnote`, `hisn_quran_passage`, `hisn_virtue` (2026-12-08) |
| 1.8.0 | `V1_8_0__translation_sources.sql` | the translations from two sources: `translation`'s source columns, `translation_text.footnotes` (2026-12-18) |
| 1.9.0 | `V1_9_0__audio_waveform.sql` | `audio_waveform` — filled at run time (2026-12-25) |
| 1.10.0 | `V1_10_0__dictionary.sql` | `dictionary`, `dictionary_entry`, `dictionary_entry_root` — filled at run time (2026-12-25) |
| 1.11.0 | `V1_11_0__dictionary_more_books.sql` | the kind of a dictionary, longer titles and chapters, an entry without a page, `ix_dictionary_entry_place` (2026-12-25) |
| 1.12.0 | `V1_12_0__ayah_word_root.sql` | `ayah_word_root` — filled at run time (2026-12-26) |
| 1.13.0 | `V1_13_0__ayah_word_meaning.sql` | `ayah_word_meaning`, `dictionary_entry_ayah` — filled at run time (2026-12-26) |
| 1.14.0 | `V1_14_0__duas.sql` | the duas and the ruqyah: `dua_book`, `dua_chapter`, `dua_item`, `dua_footnote`, `dua_quran_passage` (2026-12-26) |
| 1.14.1 | `V1_14_1__ImportDuas` | the two books, from `content/duas/` |
| 1.14.2 | `V1_14_2__CorrectDuas` | brings a database imported before the corrections of 2026-12-26 to the corrected files (texts only; nothing on a new database) |
| 1.14.3 | `V1_14_3__CorrectRuqyah` | the same work once more: five vowel slips of the ruqyah (texts only; nothing on a new database) |
| 1.15.0 | `V1_15_0__names_of_allah.sql` | the Names of Allah: `dua_name`, and `NAMES` among the kinds of `dua_book` (2026-12-26) |
| 1.15.1 | `V1_15_1__ImportNames` | the book, from `content/duas/names-sharh.json`, and its 99 Names |
| 1.16.0 | `V1_16_0__hadith_occurrence.sql` | `sunnah_hadith.occurrence`, a longer `hadith_number`: every hadith of a book is kept (2026-12-26) |
| 1.17.0 | `V1_17_0__names_in_more_books.sql` | `dua_chapter.page` and `dua_item.page` may be null, `dua_name.number` up to 100: the Names in two more books (2026-12-27) |
| 1.18.0 | `V1_18_0__adhkar_in_more_books.sql` | the kind `ADHKAR` in `dua_book.kind`, `dua_chapter.part`: the adhkar in a second book (2026-12-27) |
| 1.19.0 | `V1_19_0__hadith_books.sql` | the books of hadith that are not sunnah.com's: `hadith_book`, `hadith_section`, `hadith_chapter`, `hadith_item`, `hadith_quran_passage` — filled at the start from the private folder (2026-12-27) |
| 1.20.0 | `V1_20_0__virtues_in_a_book.sql` | the kind `VIRTUES` in `dua_book.kind`: Ibn Kathir's «فضائل القرآن»; no new table or column (2026-12-27) |
| 1.21.0 | `V1_21_0__topics.sql` | «أبواب العلم»: `topic_group`, `topic`, `topic_station`, `topic_station_chapter`, `topic_ayah`, `topic_link`; keys and titles only, written again at every start from `content/reviewed/topics.json` ([the columns](../../../tajweed-docs/docs/plan/topics-plan.md)) (2026-12-29) |
| 1.22.0 | `V1_22_0__books_of_knowledge.sql` | the kind `KNOWLEDGE` in `dua_book.kind`, for whole books of the scholars; no new table or column (2026-12-29) |
| 1.23.0 | `V1_23_0__lives.sql` | «السير»: `life`, `life_group`, `life_group_member`, `life_group_hadith`, `life_chapter`, `life_ayah`, `life_link`, `life_book`; names and keys only, no text of any book (2026-12-30, approved by the author) |
| 1.24.0 | `V1_24_0__topic_texts.sql` | `topic_station_chapter.item_from`, `item_to`: a station may point to some texts of a chapter (2026-12-30, approved by the author) |
| 1.25.0 | `V1_25_0__hadith_commentary.sql` | the scholars' commentaries on the books of hadith: `hadith_commentary`, `hadith_commentary_passage`, `hadith_commentary_link` — filled at the start from the private folder (2026-12-31, approved by the author) |
| 1.7.1 | `db/migration/V1_7_1__ImportHisnAlMuslim.java` | the book from `content/hisn-almuslim/hisn-almuslim.json` and the counts from `content/reviewed/hisn-repeat-counts.csv`, after both files' SHA-256 and every count |
| repeatable | `db/migration/R__01_Reciters.java` | the reciter catalogue from `content/reviewed/recitations.csv`; runs again when `catalogue.sha256` changes and writes only the difference |
| repeatable | `db/migration/R__02_Radios.java` | the radio stations from `content/reviewed/radios.csv`, after the reciters; the same rule |

Shared code — reading a file with its checksum, CSV, manifests, zips — is in `db.migration.support`, so no migration
depends on another. A versioned migration, once applied, is never edited; a repeatable one is rerun by design.

## `content_source` — every file the content comes from (module `source`)

One row per source file, written by the import that uses it. It feeds `GET /v1/content-version` (the apps refresh
their copies when it changes) and, later, the Sources section (F17).

| Column | Type | Meaning |
| --- | --- | --- |
| `pk_id` | serial | key |
| `code` | varchar(50), unique | stable name, e.g. `TANZIL_UTHMANI` |
| `name` | varchar(200) | the source's own name and version, e.g. "Tanzil Quran Text (Uthmani, Version 1.1)" |
| `resource_path` | varchar(300) | the file inside the application, e.g. `content/tanzil/quran-uthmani.txt` |
| `sha256` | varchar(64) | the file's SHA-256, checked by the import (64 lower-case hex digits — `ck_content_source_sha256`) |
| `licence` | varchar(100) | e.g. "CC BY 3.0 — verbatim copies only" |
| `source_url` | varchar(300) | where it was obtained, e.g. `https://tanzil.net/download/` |
| `obtained_on` | date | the day it was downloaded (or written, for our reviewed tables) |
| `created_at`, `updated_at` | timestamptz | audit |

## `surah` — the 114 surahs (module `quran`)

| Column | Type | Source |
| --- | --- | --- |
| `pk_id` | smallint, 1 – 114 | the surah's number (Tanzil metadata `index`) |
| `name_ar` | varchar(50) | Tanzil metadata `name`, e.g. «الفاتحة» |
| `name_transliteration` | varchar(50) | Tanzil metadata `tname`, e.g. "Al-Faatiha" |
| `name_en` | varchar(100) | Tanzil metadata `ename`, e.g. "The Opening" |
| `revelation_type` | varchar(10): `MECCAN` / `MEDINAN` | Tanzil metadata `type` (☐ `P0-12`: compared with the printed mushaf's index, surah by surah) |
| `revelation_order` | smallint, unique | Tanzil metadata `order` |
| `ayah_count` | smallint | Tanzil metadata `ayas`; the import checks it against the text |
| `created_at`, `updated_at` | timestamptz | audit |

## `ayah` — the 6,236 ayahs (module `quran`)

| Column | Type | Source |
| --- | --- | --- |
| `pk_id` | integer, 1 – 6236 | the ayah's place in the mushaf (Tanzil's order) |
| `surah_id` | smallint → `surah` | the surah (`fk_ayah_surah`) |
| `number_in_surah` | smallint | the ayah's number (unique with the surah — `uk_ayah_surah_number`) |
| `text_uthmani` | text | **the Tanzil Uthmani line, byte for byte** — never edited, normalised or cleaned (§6.1); a test compares all 6,236 with the file |
| `basmala_word_count` | smallint: 0 or 4 | 4 when Tanzil's line begins with the basmala: ayah 1 of every surah except 1 and 9 (Tanzil's own rule). The text keeps the basmala; a client that shows it as a heading leaves out these first 4 words. ⚠ In 95:1 and 97:1 Tanzil writes «بِّسْمِ» with a shadda; it is kept as written (☐ `P0-12`: compared with the printed copy) |
| `page` | smallint, 1 – 604 | Tanzil's Madinah page starts — verified equal to the DigitalKhatt old-Madinah layout on all 604 pages (2026-11-17) |
| `juz` | smallint, 1 – 30 | Tanzil's juz starts |
| `hizb_quarter` | smallint, 1 – 240 | Tanzil's quarter starts, with the reviewed corrections of `content/reviewed/hizb-quarter-corrections.csv` (one today: quarter 106 starts at **15:49**, as printed). Hizb = (quarter − 1) / 4 + 1 |
| `sajdah_type` | varchar(15): `RECOMMENDED` / `OBLIGATORY`, or null | Tanzil metadata `sajda` (15 places), its `type` as given |
| `created_at`, `updated_at` | timestamptz | audit |

Indexes: `ix_ayah_page`, `ix_ayah_juz`, `ix_ayah_hizb_quarter` (reading by page, juz and quarter).

## `ayah_search_text` — the search text (module `quran`, F16, since 1.2.0)

The same ayah in everyday spelling, used **only to search** — never displayed (`AGENTS.md` §8.1). Stored verbatim;
the search tidies it in memory (`ArabicSearchNormalizer`), never in the table.

| Column | Type | Value and source |
| --- | --- | --- |
| `ayah_id` | integer | the ayah (`pk_ayah_search_text`, `fk_ayah_search_text_ayah` → `ayah.pk_id`) |
| `text_simple` | text | Tanzil «Simple» (with tashkeel), byte for byte |
| `text_simple_clean` | text | Tanzil «Simple (Clean)» (without tashkeel), byte for byte |
| `created_at`, `updated_at` | timestamptz | audit |

No index in the database: the search reads the 6,236 rows once and keeps a tidied copy in memory (about 2 MB).

## The `reciter` module (F3, F4, F11, since 1.3.0)

Designed on 2026-11-22 and approved by the author («Yes, reciters next», then his four answers — documentation
repository, `docs/plan/backend-plan.md` §13). Written by `V1_3_1__ImportRecitations` from the sources' answers as
received (`docs/data-sources/README.md`); the code only reads them, except the two run-time tables at the end.

### `riwayah` — the riwayat the recitations use

| Column | Type | Value and source |
| --- | --- | --- |
| `pk_id` | smallint | mp3quran's riwayah id (1 = Hafs an Asim) |
| `name_ar` | varchar(100) | mp3quran's Arabic name, verbatim («ورش عن نافع») |
| `name_en` | varchar(150) | mp3quran's English name, verbatim |
| `rawi_ar` | varchar(50) | the part of the Arabic name before «عن» — the rawi |
| `qari_ar` | varchar(50) | the part after «عن» — the qari |
| `matches_displayed_text` | boolean | true only for Hafs an Asim, the riwayah of the shipped Tanzil text; the others are listening only (`AGENTS.md` §6.7) |
| `created_at`, `updated_at` | timestamptz | audit |

### `reciter`

| Column | Type | Value and source |
| --- | --- | --- |
| `pk_id` | smallint | our id, in the order of the selection |
| `name_ar`, `name_en` | varchar(100) | mp3quran's names (Arabic and English catalogues) |
| `mp3quran_id` | integer | his id on mp3quran (`uk_reciter_mp3quran_id`) |
| `created_at`, `updated_at` | timestamptz | audit |

### `recitation` — one reciter, one riwayah, one style, its surahs and sources

| Column | Type | Value and source |
| --- | --- | --- |
| `pk_id` | smallint | our id, the selection's (`content/reviewed/recitations.csv`) |
| `reciter_id` | smallint | → `reciter` |
| `riwayah_id` | smallint | → `riwayah`; for an mp3quran moshaf its `rewaya_id`, checked against the selection and against the moshaf's label |
| `style` | varchar(10), null | `MURATTAL` / `MUJAWWAD` / `MUALLIM` as the label names it; null when it names none (al-Minshawi's 1967 recording) |
| `name_ar`, `name_en` | varchar(150) | the source's label (mp3quran: «حفص عن عاصم - مرتل»); for an EveryAyah folder, the selection's label |
| `provider` | varchar(10) | `MP3QURAN` (surah files) or `EVERYAYAH` (ayah files) |
| `mp3quran_moshaf_id` | integer, null | mp3quran's moshaf id (`uk_recitation_mp3quran_moshaf_id`) |
| `surah_count` | smallint | how many surahs it holds |
| `has_timings` | boolean | whether ayah timings were imported |
| `created_at`, `updated_at` | timestamptz | audit |

### `recitation_surah` — which surahs a recitation holds

`pk_id` serial · `recitation_id` → `recitation` · `surah_id` → `surah` (`uk_recitation_surah`) · audit. A surah is
listed only when its audio file answered `200` with audio on the check day (`content/reviewed/audio-check.csv`).

### `audio_source` — where the files are, in the order the players try them (F11)

| Column | Type | Value and source |
| --- | --- | --- |
| `pk_id` | serial | |
| `recitation_id` | smallint | → `recitation` |
| `priority` | smallint | 1 first (`uk_audio_source_priority` with the recitation) |
| `kind` | varchar(10) | `SURAH_FILE` / `AYAH_FILE` |
| `provider` | varchar(10) | `MP3QURAN` / `EVERYAYAH` |
| `url_template` | varchar(300) | mp3quran: its `server` + `{surah}.mp3`; EveryAyah: `https://everyayah.com/data/<folder>/{surah}{ayah}.mp3` — `{surah}`, `{ayah}` as three digits |
| `bitrate_kbps` | smallint, null | EveryAyah's stated bitrate; mp3quran states none |
| `download_allowed` | boolean | false for every source until its owner allows offline downloads in writing (F28) |
| `created_at`, `updated_at` | timestamptz | audit |

### `ayah_timing` — mp3quran's ayah timings (Hafs recitations only)

`pk_id` serial · `recitation_id` · `surah_id` · `ayah_number` (0 = what is recited before ayah 1) · `start_ms` ·
`end_ms` (`ck_ayah_timing_order`: end after start; `uk_ayah_timing`) · audit. Only the ayah number and its two times
are taken from each file; mp3quran's page drawings are not. A surah's timings are imported only when they hold every
ayah of the Tanzil count and the times go forward; the ones that do not are listed with their reason in
`content/reviewed/timing-exclusions.csv`, and the import refuses both an unlisted failure and a listed surah that passes.

### Run-time state (never content)

- `audio_source_check` — `audio_source_id` (primary key, → `audio_source`) · `status` (`OK` / `FAILING`) ·
  `consecutive_failures` · `last_checked_at` · `last_ok_at` · audit. Written by the daily health check
  (`AudioSourceHealthChecker`): one `HEAD` of the source's first file; `FAILING` after three failures in a row.
- `audio_waveform` (1.9.0; approved 2026-12-11) — the loudness of one surah file, for the seek bar: `pk_id` identity · `recitation_id`, `surah_id`
  (`uk_audio_waveform_recitation_surah`) · `source_url`, `source_length`, `source_etag` (the file it was read from) · `duration_ms` · `step_ms` (100) ·
  `peaks` bytea (one byte a step, the loudest sample, 0 – 255) · `computed_at` · audit (`updated_at` = last compared with its source). Written by
  `WaveformQueue` for the surahs that are played; the sound is never kept.
- `shedlock` — ShedLock's own table, in its documented layout (`name`, `lock_until`, `locked_at`, `locked_by`), so
  that a scheduled job runs on one instance only. The one table without `pk_id` and audit columns: its layout is the
  library's.

### Recitation 38 (1.3.2, 2026-11-22)

`V1_3_2__AddHudhaifyRecitation` adds the rows of `content/reviewed/recitations-added.csv` with the checks of 1.3.1:
EveryAyah's folders named only «Hudhaify» (128, 64 and 32 kbps), which the author identified on 2026-11-22 as Sheikh
Ali al-Hudhaifi — Hafs, its own recitation (not a fallback: the recording cannot be compared with mp3quran's, whose
timings for him fail the ayah count), 114 surahs, three audio sources.

## The radio module (1.4.0 / 1.4.1, 2026-11-22) — F7

The author's answer (2026-11-22): **recitation only**. `V1_4_1__ImportRadios` reads mp3quran's two radio lists and our
decision for every channel (`content/reviewed/radios.csv`); a channel added by mp3quran stops the import until it is
decided. A kept channel must have answered with audio on the check day (`content/reviewed/radio-check.csv`).

### `radio_station`

| Column | Type | Value and source |
| --- | --- | --- |
| `pk_id` | smallint | our id, in mp3quran's order |
| `provider` | varchar(10) | `MP3QURAN` |
| `provider_key` | integer | mp3quran's channel id (`uk_radio_station_provider_key` with the provider) |
| `kind` | varchar(10) | `RECITER` (one reciter), `RECITERS` (several), `NATIONAL` (a country's station — none yet) |
| `reciter_id` | smallint, null | → `reciter`, when the channel is one of our 13 reciters |
| `riwayah_id` | smallint, null | → `riwayah`, only when the channel names it (5 channels: Warsh ×2, Khalaf, al-Susi, Qalun); the missing riwayat were added from mp3quran's list |
| `name_ar`, `name_en` | varchar(200) | mp3quran's names |
| `country_code` | varchar(2), null | a national station's country — required exactly for `NATIONAL` (`ck_radio_station_country`) |
| `broadcaster_url` | varchar(300), null | a national station's own page |
| `sort_order` | smallint | the place in the list (`uk_radio_station_sort_order`) |
| `created_at`, `updated_at` | timestamptz | audit |

### `radio_stream`

`pk_id` (serial) · `station_id` (→ `radio_station`) · `url` (varchar(300), as mp3quran publishes it) · `priority`
(1 first; `uk_radio_stream_priority`) · audit. One stream per station today.

### `radio_stream_check` — run-time state

`stream_id` (primary key, → `radio_stream`) · `status` (`OK` / `FAILING`) · `consecutive_failures` · `last_checked_at` ·
`last_ok_at` · audit. Written by the daily check (`RadioStreamHealthChecker`: a `GET` whose first 4 KB are read, up to
three tries — mp3quran's server answers `500` at times); `FAILING` after three failed days in a row.

## Content fetched at run time (1.5.0, 1.6.0, 2026-11-22)

These tables are filled by the running backend from their owners' APIs — **no migration writes their rows, and none
of their content is in a file of this repository**: HadeethEnc by the author's decision (their permission of
2026-11-22: database only), the Quran Foundation by its terms (Content Sync only).

### `content_sync` — the state of every sync

| Column | Type | Value |
| --- | --- | --- |
| `pk_id` | serial | |
| `code` | varchar(60) | `HADEETHENC`, `QF_TAFSIRS` (`uk_content_sync_code`) |
| `status` | varchar(10) | `RUNNING`, `OK`, `FAILED` |
| `last_started_at`, `last_finished_at`, `last_success_at` | timestamptz | the runs |
| `items` | integer | rows written by the last run |
| `sync_token` | text, null | the Quran Foundation's `next_sync_token`, to continue from |
| `message` | varchar(500), null | an error, in a few words (never a secret) |
| `created_at`, `updated_at` | timestamptz | audit |

### HadeethEnc (F13, F29, F35)

- `hadeethenc_category` — `pk_id` (their id) · `parent_id` (null for a root) · audit.
- `hadeethenc_category_title` — `pk_id` · `category_id` (→, cascade) · `language` · `title` (as received) · audit ·
  `uk_hadeethenc_category_title` (category, language).
- `hadeethenc_hadith` — `pk_id` (their id) · `listed_at` (when last seen in their list) · audit. A hadith no longer
  listed is removed — only when the new list holds at least 90 % of the stored ones.
- `hadeethenc_hadith_category` — `pk_id` · `hadith_id` · `category_id` (both →, cascade) · audit; from the Arabic
  answer's `categories`.
- `hadeethenc_hadith_text` — one row per hadith and language, **exactly as received**: `title`, `hadeeth`,
  `hadeeth_intro`, `attribution`, `grade`, `explanation`, `hints` and `words_meanings` (the received JSON arrays, as
  text), `reference`, `sha256` (of the whole answer), `fetched_at` · audit · `uk_hadeethenc_hadith_text`. An answer
  without its id, title, text or grade is refused and the stored row kept.

Changes from the proposal (`docs/plan/backend-plan.md` §14.2 of the documentation repository): `hints` and
`words_meanings` are `text` holding the received JSON, not `jsonb` (they are only stored and passed on, never queried);
`hadeethenc_hadith` has `listed_at` instead of `fetched_at` (each text has its own `fetched_at`);
`content_sync.last_success_at` added (the schedule looks at the last success, not the last run).

### sunnah.com (F13, since 1.6.0 — approved by the author 2026-12-07)

Every table: `pk_id`, audit columns, named constraints, `ON DELETE CASCADE` to its parent. Texts exactly as received.

- `sunnah_collection` — `name` (their key, unique) · `position` (their order) · `has_books` · `has_chapters` ·
  `total_hadith` · `total_available_hadith` · `fetched_at`.
- `sunnah_collection_text` — `collection_id` · `language` · `title` · `short_intro` · unique (collection, language).
- `sunnah_book` — `collection_id` · `book_number` (text: some are not numbers) · `position` · `hadith_start_number` ·
  `hadith_end_number` · `number_of_hadith` · `fetched_at` (a book refreshed after 25 days; a stopped run resumes at the
  first book not fetched) · unique (collection, book_number).
- `sunnah_book_text` — `book_id` · `language` · `name`.
- `sunnah_chapter` — `book_id` · `chapter_key` · `position` · unique (book, chapter_key).
- `sunnah_chapter_text` — `chapter_id` · `language` · `chapter_number` · `chapter_title` · `intro` · `ending`.
- `sunnah_hadith` — `collection_id` · `book_id` · `chapter_id` (null when none; `SET NULL`) · `hadith_number`
  (varchar(100) since 1.16.0: a few are lists, one is empty) · `occurrence` (since 1.16.0: the 1st, 2nd … hadith of the
  book under one number, as sunnah.com gives them) · `position` · `fetched_at` · **unique (book, hadith_number,
  occurrence)**.
- `sunnah_hadith_text` — `hadith_id` · `language` · `urn` (their id of the text; indexed, not unique) ·
  `chapter_number` · `chapter_title` · `body` · `sha256` · unique (hadith, language).
- `sunnah_hadith_grade` — `hadith_text_id` · `position` (the order received) · `graded_by` (may be empty) · `grade`.

Changes from the proposal (`docs/plan/sunnah-com-plan.md` §3 of the documentation repository): the `position` columns
(their order kept); a hadith is unique in its book, not its collection (Malik's Muwatta numbers every book from 1);
`urn` not unique and `graded_by` nullable (as the API gives them). `content_sync.status` gains `PAUSED` (the day's limit
reached; `sync_token` keeps `requests:<date>:<n>`).

### The books of hadith of their own editions (F13, since 1.19.0 — approved by the author 2026-12-27)

Malik's Muwatta (the narration of Yahya al-Laythi) and the Sunan of al-Darimi, read once by `HadithBookImport` from the private
folder `NAME_BOOKS_FOLDER`; a corrected file replaces its book whole, under the same `hadith_book.pk_id`. Apart from the
`sunnah_*` tables, which belong to sunnah.com's sync. Every table also has `created_at` and `updated_at`.

- `hadith_book` — `pk_id` · `code` (unique; in small letters with hyphens it is the collection's name in the API:
  `muwatta-yahya`) · `title` · `author` · `narrator` (null when none) · `edition` · `source_url` · `sha256` of its file.
- `hadith_section` — a «كتاب»: `book_id` · `position` (unique in the book) · `number_in_book` as printed (null for the
  introduction, `0` in the API) · `title` · `page`.
- `hadith_chapter` — a «باب»: `section_id` · `position` (unique in the section) · `title` (null when it has none) · `page`.
- `hadith_item` — `chapter_id` · `position` (unique in the chapter) · `number_in_book` (a text: «1224 م»; null when the
  edition does not number it) · `text` (plain, a line break between paragraphs, the Quran between ﴿ ﴾) · `page`.
- `hadith_quran_passage` — `item_id` · `occurrence` (its n-th ﴿ ﴾; unique in the item) · `surah_id` · `ayah_from` · `ayah_to` ·
  `word_from` · `word_to` (null when whole): shown from the Tanzil text, as in `dua_quran_passage`.

### The commentaries on the books of hadith (F13, since 1.25.0 — approved by the author 2026-12-31)

Ibn Hajar's «فتح الباري» on al-Bukhari and al-Nawawi's on Muslim, read by `HadithCommentaryImport` from the private folder
`NAME_BOOKS_FOLDER`: a corrected file replaces its commentary whole. When sunnah.com's hadiths are not there yet, or some were
taken out and came again, the links are written again at the next start and after every sync.

- `hadith_commentary` — `pk_id` · `code` (unique: `FATH_BARI`) · `collection_id` (→ `sunnah_collection`) · `title` · `author` ·
  `author_died` (hijri) · `edition` · `source_url` · `sha256` of its file · `created_at`, `updated_at`.
- `hadith_commentary_passage` — `commentary_id` · `position` (unique in the commentary) · `number_in_book` (as the book prints it;
  null for what it says of a whole chapter) · `volume` · `page` · `text` (a line break between paragraphs) · `created_at`,
  `updated_at`.
- `hadith_commentary_link` — `passage_id` · `hadith_id` (→ `sunnah_hadith`), the two its key: a passage may explain several
  hadiths. It goes with either of them (cascade).

HadeethEnc's short explanations need no table: `HadithExplanationIndex` joins them to the hadiths by their words, in memory.

### The tafsirs (F5, F26)

- `tafsir` — `pk_id` (the Quran Foundation's resource id) · `provider` (`QURAN_FOUNDATION`) · `name_ar`, `name_en`,
  `author_ar`, `author_en`, `language` (as their lists give them) · `sort_order` (our choice:
  `content/reviewed/tafsirs.csv`, `uk_tafsir_sort_order`) · audit.
- `tafsir_text` — `pk_id` · `tafsir_id` (→, cascade) · `source_record_id` (their record id; `uk_tafsir_text_record`
  with the tafsir) · `ayah_id`, `ayah_to_id` (→ `ayah`: the range the text covers — their `group_verse_key_from` /
  `group_verse_key_to`, or `verse_key`; `ck_tafsir_text_range`) · `text` (as received, HTML; empty when they have none)
  · `synced_at` · audit · index `ix_tafsir_text_ayah`. An ayah's text is the row whose range covers it.

Change from the proposal: `source_record_id` added (a row change or deletion names the record), and `ayah_to` became
`ayah_to_id` (a foreign key like `ayah_id`).

## `mushaf_line` — the lines of the printed mushaf (module `quran`, F2, since 1.7.0)

The printed Madinah mushaf of 1405H, line by line: 9,046 rows — 604 pages of 15 lines (8 on pages 1 and 2). Only
positions are stored; the text is always `ayah.text_uthmani` (`AGENTS.md` §6.1). Approved by the author on 2026-11-26.

| Column | Type | Value |
| --- | --- | --- |
| `pk_id` | serial | the row |
| `page` | smallint, 1 – 604 | the page |
| `line` | smallint, 1 – 15 | the line; `uk_mushaf_line_page_line` (page, line) |
| `kind` | varchar(12): `SURAH_HEADER` / `BASMALA` / `TEXT` | what the line holds |
| `surah_number` | smallint → `surah` | a header's or a basmala's surah; null on a text line |
| `first_ayah_id`, `first_word` | integer → `ayah`, smallint ≥ 0 | a text line's first word: the index, from 0, of the ayah text's space-separated words |
| `last_ayah_id`, `last_word` | likewise | its last word — the pause marks and the sajdah sign written after it belong to the line |
| `created_at`, `updated_at` | timestamptz | audit |

`ck_mushaf_line_shape`: a text line has its four positions and no surah; a header or a basmala has its surah and no
positions. The basmala's four words in front of an ayah 1 are never on a text line (the `BASMALA` line draws them).

## `qf_mushaf_word` — the King Fahd QCF V1 glyphs (module `quran`, F2, since 1.8.0)

The words of the Quran Foundation's mushaf 2 — «QCF V1, King Fahd Complex Mushaf 1405 hijri print» — each as the
glyph of its page's QCF V1 font: 83,665 rows (77,429 words and 6,236 ayah numbers, the first real snapshot,
2026-11-27). Filled only by `QfMushafSync` from their Content Sync (`mushafs:2`; their terms: the only permitted
offline copy, synced at least every 7 days, never in a repository). A glyph only draws the text: what is copied and
searched is always `ayah.text_uthmani` (`AGENTS.md` §6.1). Approved by the author on 2026-11-27.

| Column | Type | Value |
| --- | --- | --- |
| `pk_id` | serial | the row |
| `mushaf_id` | smallint | their mushaf id (2) |
| `qf_word_id` | integer | their record's id — the key of their row changes; `uk_qf_mushaf_word` (mushaf_id, qf_word_id) |
| `ayah_id` | smallint → `ayah` | the ayah (their verse ids are ours, 1 – 6236 in order — checked) |
| `position` | smallint ≥ 1 | the order on the page (their `position_in_page`; their `position_in_line` has gaps and repeats, so it is not used) |
| `char_type` | varchar(4): `word` / `end` | a word, or the ayah's number |
| `page`, `line` | smallint, 1 – 604, 1 – 15 | where it stands — also the font that draws it (`p{page}`) |
| `glyph` | varchar(8) | the glyph's characters in the page's font, as received |
| `synced_at` | timestamptz | when it was synced |
| `created_at`, `updated_at` | timestamptz | audit |

The sync stores a snapshot only when it agrees with `mushaf_line`: 604 pages, one number for every ayah, every line
of theirs a text line of ours holding the same ayahs — the one difference allowed is an ayah's number opening the
next line (566 lines, as the King Fahd print sets them; never the next page). Index `ix_qf_mushaf_word_page`
(mushaf_id, page, position).

### Recitations added on 2026-12-01 (history — 1.11.1; now rows of `recitations.csv`)

Recitations 39 – 51 and reciters 14 – 22, from `content/reviewed/recitations-2026-12-01.csv` — the same columns, the
same checks as 1.3.1 (every audio file present, every timing file against the Tanzil count, EveryAyah fallbacks only
when measured the same recording); a new reciter takes the next id with mp3quran's names.

### Recitations added on 2026-12-01, second time (history — 1.11.2)

Recitations 52 – 54 and reciters 23 – 24 (Ahmed Amer; Mustafa Ismail's murattal and mujawwad), from
`content/reviewed/recitations-2026-12-01b.csv`, by the same code as 1.11.1.

### The recommended reciters, 2026-12-01 (history — 1.11.3)

Recitations 55 – 95 and reciters 25 – 48, from `content/reviewed/recitations-2026-12-01c.csv`, by the code of 1.11.1;
riwayah 12 (al-Duri an al-Kisai) added for Alafasy's six surahs; four surahs' timings left out
(`timing-exclusions-2026-12-01c.csv`).

## The Arabic dictionary — `dictionary`, `dictionary_entry`, `dictionary_entry_root` (module `dictionary`, F52, since 1.10.0)

Approved by the author on 2026-12-25, with the changes of 1.11.0 (`tajweed-docs/docs/plan/dictionary-plan.md` §2). No migration writes the rows: `DictionaryImport` reads the
110 files named in `content/reviewed/dictionaries.json` once, by a switch that is off by default. 52 books, 250,132 entries, about 620 MB with the indexes. A book that left the application is deleted at the start (`GONE` in `DictionaryImport`).

| Table | Columns |
| --- | --- |
| `dictionary` | `pk_id` · `code` (unique) · `category` (`LANGUAGE`, `GHARIB`, `TERMS`, `TOPICS`, `COLLOQUIAL`) · `title`, `author`, `death_year_hijri`, `edition`, `publisher`, `source_url` · `entry_count` · `position` (unique) · audit |
| `dictionary_entry` | `pk_id` · `dictionary_id` · `source_number` (the source's stable number) · `position` (the book's order) · `head` · `text` (as the file has it, never empty) · `volume`, `page` (null where the source gives none), `chapter` · `is_section` (a chapter's introduction) · `root_inferred` · `search_vector` (GIN; the tidied words, a title's with «^» before them) · audit; unique (`dictionary_id`, `source_number`) and (`dictionary_id`, `position`); `ix_dictionary_entry_place` (`pk_id`, with `dictionary_id` and `position`): counting and ordering results without reading the entries |
| `dictionary_entry_root` | `entry_id`, `root` (together the key; index on `root`) — an entry may stand under two roots |

The state of the import is the row `DICTIONARIES` of `content_sync`, with the source's commit and the version of the word rules: when either changes,
the next start with the switch on writes the books again.

## The roots of the Quran's words — `ayah_word_root` (module `dictionary`, F52, since 1.12.0)

Approved by the author on 2026-12-26 (`tajweed-docs/docs/plan/ayah-word-dictionary-plan.md` §4). No migration writes the rows: `WordRootImport` reads the
Quranic Arabic Corpus 0.4 once, by a switch that is off by default. 49,968 rows, 1,642 roots. The text of the ayahs is not touched.

| Column | What |
| --- | --- |
| `ayah_id` | → `ayah` |
| `word` | The word's place, from 0, among the parts of `ayah.text_uthmani` between single spaces, as in `mushaf_line`: the basmala before a surah and the pause marks count |
| `root` | Its root (index). The three columns are the key: one word, 20:94, has two roots |

The state of the import is the row `WORD_ROOTS` of `content_sync`.

## The meanings of the ayahs' words — `ayah_word_meaning`, `dictionary_entry_ayah` (module `study`, F34, since 1.13.0)

Approved by the author on 2026-12-26 (`tajweed-docs/docs/plan/ayah-short-meaning-plan.md` §4). No migration writes the rows.

### `ayah_word_meaning` — «معاني الكلمات» of QuranEnc

3,654 rows: only the ayahs that have a meaning.

| Column | What |
| --- | --- |
| `ayah_id` | The key, → `ayah` |
| `text` | As received, never empty: a line for each word, a colon between it and its meaning |
| `synced_at` | When it was read |
| `created_at`, `updated_at` | audit |

The state is the row `QURANENC_WORD_MEANINGS` of `content_sync`; its `sync_token` is the checksum of the whole text (a line for each row: «surah:ayah», a tab, the text).

### `dictionary_entry_ayah` — the ayah an entry of the dictionary explains

The entries of «غريب القرآن» of ابن قتيبة: 3,384 of the 3,436 whose chapter gives an ayah's number. Places only, no text.

| Column | What |
| --- | --- |
| `entry_id` | → `dictionary_entry`; goes with it |
| `ayah_id` | → `ayah` (index); the two are the key: a phrase may run over two ayahs |
| `first_word`, `last_word` | The phrase's place in the ayah, counted as `ayah_word_root.word` |

The state is the row `ENTRY_AYAHS` of `content_sync`. Fill it again after the dictionary is read again.

## Nearby mosques — `osm_mosque_cell`, `osm_mosque` (module `mosque`, F46, since 1.9.0)

Approved by the author on 2026-11-29 (the columns proposed in `tajweed-docs/docs/data-sources/candidates-2026-11-27.md`
§3.1). OpenStreetMap's data, © OpenStreetMap contributors, under the ODbL; this is a derived database, offered under
the same licence through `/v1/mosques`. No migration writes the rows: the service asks Overpass for a half-degree
square the first time a client asks for it, and again after 30 days (`OSM_REFRESH_AFTER`).

### `osm_mosque_cell` — a square asked once

| Column | Type | Meaning |
| --- | --- | --- |
| `pk_id` | serial | the row |
| `cell` | varchar(16), unique `uk_osm_mosque_cell_cell` | `latIndex:lonIndex` — the south-west corner times two (`60:62` = 30° – 30.5° N, 31° – 31.5° E) |
| `mosque_count` | integer ≥ 0 | how many mosques it has — a square with none is kept too, so it is not asked again |
| `fetched_at` | timestamptz | when Overpass was asked |
| `created_at`, `updated_at` | timestamptz | audit |

### `osm_mosque` — a mosque as OpenStreetMap maps it

| Column | Type | Meaning |
| --- | --- | --- |
| `pk_id` | serial | the row |
| `cell_id` | integer → `osm_mosque_cell` (`fk_osm_mosque_cell`, on delete cascade; `ix_osm_mosque_cell`) | the square its centre lies in |
| `osm_type`, `osm_id` | varchar(8) in (`node`, `way`, `relation`), bigint; unique `uk_osm_mosque` | OpenStreetMap's element (its page: openstreetmap.org/{type}/{id}) |
| `name`, `name_ar` | varchar(300), null | the tags `name` and `name:ar` as mapped |
| `latitude`, `longitude` | numeric(9,6) | the node, or the centre of a building's outline |
| `osm_timestamp` | timestamptz, null | when the element was last edited in OpenStreetMap |
| `imported_at` | timestamptz | when it was read |
| `created_at`, `updated_at` | timestamptz | audit |

An element whose centre lies in a neighbouring square is left to that square, so every mosque is kept once. The
editors' user names and ids, which Overpass returns with `meta`, are never written.

## The translations of the meanings — `translation`, `translation_text` (module `translation`, §8.9, since 1.4.0)

Approved by the author on 2026-12-01; two sources since 1.8.0 (the author, 2026-12-18: a translation on both is shown
from both, each with its source). The Quran Foundation's rows are kept through its Content Sync — their only permitted
way to keep a copy, synced at least every 7 days; QuranEnc's from its API, as IslamHouse asked on 2026-12-15. Neither
is ever in a repository. The chosen translations: `src/main/resources/content/reviewed/translations.csv`.

| Column | Type | Meaning |
| --- | --- | --- |
| `translation.pk_id` | integer | ours: the Quran Foundation's resource id for its rows, from 5001 for QuranEnc's |
| `translation.provider` | varchar(20) in (`QURAN_FOUNDATION`, `QURANENC`) | where it is kept from |
| `translation.source_key` | varchar(60); unique with `provider` | the source's own id: the resource id, or QuranEnc's key (`english_saheeh`) |
| `translation.quranenc_key` | varchar(60), null | its QuranEnc page; for a Quran Foundation row, the page that reviewed it |
| `translation.source_version` | varchar(20), null | QuranEnc's `version`; null for the Quran Foundation and for a key QuranEnc's list omits |
| `translation.source_updated_at` | timestamptz, null | QuranEnc's `last_update` |
| `translation.checked_at` | timestamptz, null | when the QuranEnc sync last compared it with its source |
| `translation.name` | varchar(300) | its name, as the source gives it (the reviewed list's until then) |
| `translation.translator` | varchar(300) | the translator: QuranEnc's description, or the reviewed list's |
| `translation.language` | varchar(8) | the interface language it serves |
| `translation.sort_order` | smallint, unique | its place in the list |
| `translation_text.translation_id` | integer → `translation` (on delete cascade) | the translation |
| `translation_text.source_record_id` | integer; unique with `translation_id` | the Quran Foundation's row id |
| `translation_text.ayah_id` | smallint → `ayah` (`ix_translation_text_ayah`) | the ayah |
| `translation_text.text` | text | as received — its footnote marks included (`<sup foot_note=…>`, or QuranEnc's `[4]`); empty when the source has none |
| `translation_text.footnotes` | text, null | QuranEnc's footnotes, as received |
| `synced_at`, `created_at`, `updated_at` | timestamptz | the sync, audit |

A snapshot (or QuranEnc's 114 surahs) replaces a translation only when it holds every one of the 6,236 ayahs once; a
translation no longer in the list is removed with its texts, each sync removing only its own provider's rows. QuranEnc's
translation is fetched again only when its listed version changes, or every 30 days when the list omits its key.

## The adhkar — «حصن المسلم» (module `adhkar`, F12 and F29, since 1.7.0)

Approved by the author on 2026-12-08 (`tajweed-docs/docs/plan/adhkar-hisn-plan.md` §3; the Quran passages' columns as
he approved them the same day). The book «حصن المسلم من أذكار الكتاب والسنة» by Sa'id ibn Ali ibn Wahf al-Qahtani, as
printed in the official PDF of his site (`binwahaf.com/ar/book/854/`): the text rebuilt from the names of the glyphs of
its fonts, nothing typed (`docs/data-sources/README.md`). The book's notice allows it to be printed and distributed free
of charge, without deletion, addition or change. The import, `V1_7_1__ImportHisnAlMuslim`, checks before writing a
row: both files' SHA-256; the counts (134 parts, 267 adhkar, 314 footnotes, 27 Quran passages, 52 virtues, 22 counts);
the order of the parts and the adhkar; every footnote mark present once, in the text of its footnote's owner; every
Quran passage inside its owner's ﴿ ﴾ and inside its surah; every count's words inside its dhikr.

| Table · column | Type | Meaning |
| --- | --- | --- |
| `hisn_chapter.pk_id` | smallint, −1 – 132 | the book's part: −1 its preface, 0 «فضل الذكر», 1 – 132 its chapters |
| `hisn_chapter.title` | text | as printed |
| `hisn_chapter.page` | smallint | its page in the author's PDF |
| `hisn_chapter.text` | text, null | the part's own text before its adhkar (the preface, «فضل الذكر», a chapter's opening) |
| `hisn_item.pk_id` | smallint, 1 – 267 | the dhikr's number in the book |
| `hisn_item.chapter_id` | → `hisn_chapter` | its chapter |
| `hisn_item.number_in_chapter` | smallint, null | its number inside the chapter when the book numbers it; unique with the chapter |
| `hisn_item.page` | smallint | its page |
| `hisn_item.text` | text | as printed; the footnote marks as `⟦page:marker⟧`, the Quran between ﴿ ﴾ |
| `hisn_item.repeat_count`, `repeat_text` | smallint > 1, text | the count and its words in the book (`content/reviewed/hisn-repeat-counts.csv`); both null when the dhikr has no single count |
| `hisn_item.sunnah_hadith_number` | varchar(20) | its number in sunnah.com's `hisn` collection |
| `hisn_footnote.chapter_id` / `item_id` | → (exactly one) | the part or the dhikr whose text carries the mark |
| `hisn_footnote.page`, `marker` | smallint; unique together | where the footnote is printed and its number on that page |
| `hisn_footnote.text` | text | the takhrij or note, as printed |
| `hisn_quran_passage.chapter_id` / `item_id` | → (exactly one) | its owner |
| `hisn_quran_passage.occurrence` | smallint | the n-th ﴿ ﴾ of the owner's text; unique with the owner |
| `hisn_quran_passage.surah_id`, `ayah_from`, `ayah_to` | → `surah`, smallint | the ayahs |
| `hisn_quran_passage.word_from`, `word_to` | smallint, null | when the book quotes part of an ayah: the first word of `ayah_from` and the last of `ayah_to`, counting the pieces of Tanzil's text that hold a letter; null = the whole ayah |
| `hisn_virtue.position` | smallint, unique | its order on the virtues page |
| `hisn_virtue.kind` | `FADL_AL_DHIKR` · `CHAPTER` · `FOOTNOTE` · `ITEM` | a piece of «فضل الذكر» (the text before that footnote's mark), a dhikr of a «فضل» chapter, a footnote, a dhikr |
| `hisn_virtue.item_id` / `footnote_id` | → (exactly one) | what it points at — the text is never repeated |

Every table has the audit columns. The Quran is never shown from the book's letters: the API gives the ayahs of every
passage from `ayah.text_uthmani` (Tanzil), cut at `word_from` / `word_to`.

## The duas, the ruqyah and the Names of Allah (module `dua`: F23 and F38 since 1.14.0, F39 since 1.15.0)

Approved by the author on 2026-12-26 (`tajweed-docs/docs/plan/duas-ruqyah-plan.md` §4). Two books of Sa'id ibn Ali ibn Wahf
al-Qahtani as printed: «الدعاء من الكتاب والسنة» and «العلاج بالرقى من الكتاب والسنة» (`docs/data-sources/README.md`). His notice
allows them to be printed and distributed free of charge, without deletion, addition or change. The import,
`V1_14_1__ImportDuas`, checks before writing a row: each file's SHA-256; the counts (duas: 6 chapters, 215 items, 165
footnotes, 53 Quran passages, 1 count; ruqyah: 19, 170, 133, 29, 2); the order; every footnote mark present once, in the
text of its footnote's owner; every passage inside its owner's ﴿ ﴾ and inside its surah.

The third book, «شرح أسماء الله الحسنى في ضوء الكتاب والسنة» (approved the same day, `tajweed-docs/docs/plan/names-of-allah-plan.md` §4),
is written by `V1_15_1__ImportNames` after the same checks (83 chapters, 564 items, 592 footnotes, 373 Quran passages) and two
more: 99 Names numbered 1 – 99, and each Name inside the title of the chapter it points to.

Two more books of the Names (approved on 2026-12-27) are not in the repository: «تفسير أسماء الله الحسنى» of al-Zajjaj (98 chapters, 276 items, 44 Quran
passages, 99 Names, no page numbers) and the part of «شأن الدعاء» of al-Khattabi on the Names, pages 21 – 113 (94, 280, 113, 100). `PrivateBookImport` writes them,
after the same checks, from the folder named by `NAME_BOOKS_FOLDER`; without it the tables hold three books.

A book of adhkar (approved on 2026-12-27) comes from the same folder: al-Nawawi's «الأذكار» (359 chapters, 327 of them in 23 parts, 1,507 items, 298 Quran passages). Its
hadiths are numbered through the whole book, 1 – 1091, and 162 is printed twice: a number may go on from the chapter before, or repeat the one before it.

Two more books come from it (approved on 2026-12-27): Ibn al-Qayyim's «الطب النبوي», of the kind `RUQYAH` (195 chapters in its parts, 484 items, 115 Quran
passages), and Ibn Kathir's «فضائل القرآن», of the kind `VIRTUES` (31 chapters, 238 items, 103 Quran passages). Their items have no numbers.

Two more, of the kinds already there (2026-12-27): Ibn Taymiyyah's «الكلم الطيب», `ADHKAR` (63 chapters, 263 items without numbers, 51 Quran passages), and al-Bayhaqi's
«الدعوات الكبير», `DUA` (138 chapters in its two volumes, 675 items, the hadiths numbered 1 – 671, 41 Quran passages; the pages of its items are null).

The third book of `DUA` (2026-12-29): al-Tabarani's «الدعاء» (346 chapters, the first his preface in `intro`; 2,251 items numbered 1 – 2251, 303 Quran passages; the pages
of its items are null; `part` is a heading of the book that another heading follows at once).

The second book of `VIRTUES` (2026-12-27): al-Nasa'i's «فضائل القرآن», from his «السنن الكبرى» (62 chapters, 126 items numbered 7922 – 8047 as printed, 18 Quran passages; the
pages of its items are null).

The third book of `VIRTUES` (2026-12-29): al-Nawawi's «التبيان في آداب حملة القرآن» (122 chapters, the first his preface and the others in `part` «الباب الأول» – «الباب العاشر»; 238 items,
their numbers and pages null; 117 Quran passages).

The books of `KNOWLEDGE` (2026-12-29), all from the private folder: al-Bayhaqi's «البعث والنشور» (74 chapters, 3,014 items with the book's numbers 1 – 1192, 841 Quran passages), and without
numbers al-Qurtubi's «التذكرة» (296, 6,144, 1,282), Ibn al-Qayyim's «حادي الأرواح» (137, 1,084, 571), Ibn Rajab's «التخويف من النار» (86, 1,870, 471) and «أهوال القبور» (30, 985, 90).
Since 2026-12-30 also Ibn Hisham's «السيرة النبوية» (264, 5,844, 875), Ibn al-Qayyim's «زاد المعاد» (1,037 in the five volumes of `part`, 10,149, 1,012) and Ibn Kathir's «قصص الأنبياء» (86, 1,177, 867), then al-Suyuti's «تاريخ الخلفاء» (154, 2,953, 103; `part` is the caliph of the first four, then the dynasty), then fifteen books of
biographies with chosen lives only (111 chapters, 2,544 items, [the list](../../../tajweed-docs/docs/sessions/2026-12-30-sciences-scholars.md)).
Their chapters are those `topic_station_chapter.dua_chapter_id` points to.

A third book of `ADHKAR` beside «حصن المسلم» (2026-12-27): his «عمل اليوم والليلة», from the same work (380 chapters in no parts, 1,175 items, 71 Quran passages). Its numbers are
those printed, 9743 – 10913; five items have none, and one stands under two, 9775 and 9776: the file's `numberTo` says the second, and only the check before the import reads it.

| Table · column | Type | Meaning |
| --- | --- | --- |
| `dua_book.code` | varchar(30), unique | `DUA_KITAB_SUNNAH`, `RUQYAH_KITAB_SUNNAH`, `ASMA_SHARH`; from the private folder `ASMA_ZAJJAJ`, `ASMA_KHATTABI`, `ADHKAR_NAWAWI`, `TIBB_NABAWI`, `FADAIL_QURAN`, `KALIM_TAYYIB`, `DAWAT_KABIR`, `FADAIL_NASAI`, `YAWM_NASAI`, `YAWM_SUNNI`, `WABIL_SAYYIB`, `DUA_TABARANI`, `TIBYAN_NAWAWI` |
| `dua_book.kind` | `DUA` · `RUQYAH` · `NAMES` · `ADHKAR` (since 1.18.0) · `VIRTUES` (since 1.20.0) · `KNOWLEDGE` (since 1.22.0) | the section it is shown in |
| `dua_book.title`, `author`, `edition`, `source_url` | text | shown on every screen |
| `dua_book.sha256` | char(64) | of the content file its rows came from |
| `dua_chapter.book_id`, `position` | → `dua_book`, smallint; unique together | its place in the book, from 1 |
| `dua_chapter.title`, `page` | text, smallint | as printed; the page is null when the text names none (since 1.17.0) |
| `dua_chapter.part` | text, null | the part of the book it stands in («كتاب أذكار الصيام»); null for none (since 1.18.0) |
| `dua_chapter.text` | text, null | a chapter that is prose, a line per paragraph — or only the mark of a footnote that stands on the title |
| `dua_item.chapter_id`, `position` | → `dua_chapter`, smallint; unique together | its place in the chapter |
| `dua_item.number_in_book` | smallint, null | the dua's or the point's number; null for a paragraph between them |
| `dua_item.text`, `page` | text, smallint | as printed, the page null when the text names none (since 1.17.0); a text that starts with `§ ` is a heading of the book inside the chapter |
| `dua_item.repeat_count`, `repeat_text` | smallint > 1, text | the count and its words in the book; both null when it gives no single count |
| `dua_footnote.chapter_id` / `item_id` | → (exactly one) | whose text carries the mark `⟦page:position⟧` |
| `dua_footnote.page`, `position`, `text` | smallint, smallint, text | the takhrij or note, as printed |
| `dua_quran_passage.…` | | as `hisn_quran_passage`: the n-th ﴿ ﴾, its ayahs, and the quoted words when it is part of an ayah |
| `dua_name.book_id`, `number` | → `dua_book`, smallint 1 – 100 (99 before 1.17.0); unique together | the book's own number of the Name |
| `dua_name.chapter_id` | → `dua_chapter` | the entry that explains it; one entry can explain several Names |
| `dua_name.name` | text | the Name as the entry's title writes it |

Every table has the audit columns. As in the adhkar, the Quran comes from `ayah.text_uthmani`, never from the book's letters.

## Planned (not created yet)

- The other modules of `AGENTS.md` §9 (library, Dorar …), each written here first.
