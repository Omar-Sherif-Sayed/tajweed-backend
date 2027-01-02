# AGENTS.md — tajweed-backend

> **What there is** (2027-01-01): the Quran, its search and its printed pages; the reciters and the radio; the hadith (HadeethEnc, sunnah.com, and the editions of our own), with their
> commentaries; the tafsirs, the translations, the meanings of the words and the dictionary; the adhkar and the books; the subjects and the Lives; the mosques. Flyway: 20 versioned migrations.
> How it came to be, task by task: [`docs/history.md`](docs/history.md), then the session records of the documentation repository.

## Read first

This repository is one of six. The product's scope, the binding rules (correct data only, no advertisements, no
login, 22 languages), the decisions and the task list live in the **parent `AGENTS.md`** of the documentation
repository:

- in the working folder: `../tajweed-docs/AGENTS.md` (the six repositories sit side by side in the working folder);
- on GitHub: <https://github.com/tajweedforall/tajweed-docs/blob/main/AGENTS.md>.

Read the parent file's §0 (state and next task), §1 (working agreement), §6 (data integrity rules), §8.14 (Dorar's
binding rules) and §9 (backend conventions) before any work here. The plan this scaffold follows, with the reason for
every library, is `docs/plan/backend-plan.md` of the documentation repository.

## Rules that apply to every change here

1. **Plan, ask, then code** (parent §1). A database change lists the exact tables and columns for the author's
   approval before the migration is written.
2. **Javadoc everywhere** (the author, 2026-11-21: «javadoc on the code everywhere, to be readable in the future»):
   every package (`package-info.java`), type, constructor, method and field of `src/main` has a Javadoc comment that
   says what it is for and why; every test class says what it proves, every test method has a `@DisplayName`.
   **The build enforces it**: Checkstyle (`config/checkstyle/checkstyle.xml`, Javadoc rules only) fails on a missing
   comment, and the Javadoc tool (`-Xdoclint:all,-missing -Werror`) fails on a broken one.
3. **Document everything**: after every task, update this file (state, structure, conventions), `README.md` and
   `docs/README.md`; the parent repository records the task's status.
4. **No secret in the repository** — it is public. Secrets only in environment variables (`docs/setup/settings.md`).
5. **Every user-facing text in the 22 languages**: a new message key goes into all 22 files of
   `src/main/resources/i18n/` (`MessageFilesTest` fails otherwise). Religious content is never translated by us
   (parent §6.10).
6. **Commits** as Omar Sherif with his address (set per repository), no AI co-author line; push at the end of a task.

## Versions (checked on Maven Central, postgresql.org and Docker Hub on 2026-11-21 — task P0-06)

| Part | Version | How it is set |
| --- | --- | --- |
| Java | 25 (Temurin in CI, Oracle JDK 25.0.5 on the author's machine) | Gradle toolchain |
| Gradle | 9.9.2 | wrapper |
| Spring Boot | 4.2.0 (Spring Framework 7.1.0, Spring Data 2026.1.0) | plugin |
| `io.spring.dependency-management` | 1.1.7 | plugin |
| Hibernate 7.4.15 · Flyway 12.11.0 · PostgreSQL JDBC 42.7.14 · Jackson 3.1.8 · Lombok 1.18.48 · Caffeine 3.3.1 | — | managed by Spring Boot (no version in `build.gradle`) |
| JUnit Jupiter 6.1.3 · AssertJ 3.27.7 · Mockito 5.24.0 · Testcontainers 2.0.5 | — | managed by Spring Boot |
| springdoc-openapi | 3.2.1 (built on Spring Boot 4.2.0) | `ext.springdocVersion` |
| Bucket4j | 8.22.0 | `ext.bucket4jVersion` |
| ArchUnit | 1.5.1 | `ext.archunitVersion` |
| Checkstyle | 14.4.0 | `checkstyle.toolVersion` |
| PostgreSQL | 18 (`postgres:18` image; 18.7 on 2026-11-21) | `compose.yaml`, `TestcontainersConfiguration` |
| ShedLock | 7.11.0 (2026-11-22) | `ext.shedlockVersion` |
| sqlite-jdbc (the `bundle` source set only) | 3.54.1.0 (2026-11-22) | `ext.sqliteJdbcVersion` |
| Runtime image | `eclipse-temurin:25-jre` | `Dockerfile` |
| CI actions | checkout v7, setup-java v6, gradle/actions v6, upload-artifact v7 | `.github/workflows/ci.yml` |

## Rules learnt, by module (why, and the whole story: [`docs/history.md`](docs/history.md))

**Every book and text**
- A text taken from OpenITI, Wikisource, sunnah.com, HadeethEnc, the Quran Foundation or QuranEnc is **never in a file of this repository**: private books are read once at start from `NAME_BOOKS_FOLDER`,
  each after its SHA-256. A corrected file needs its new SHA-256 in `PrivateBookImport.BOOKS`; the book is then replaced whole and keeps its number.
- A new book of a kind already there is a file in the private folder and an entry of `PrivateBookImport.BOOKS`, with its `kind`; no migration. A book taken out stays in a database until its code is in the
  `GONE` of `PrivateBookImport` or `DictionaryImport`.
- **No Shia author or scholar, nothing that encourages wine** (R22). A hidden passage (R23) only in the books of `HIDES`, of science, geography or medicine: a religious book is whole or absent. No line of ours beside a book's words.
- A text in the repository is corrected only in its file, with a row in its `corrections`, its new SHA-256 in the import, and a migration for the databases that hold it.
- `BookContent.write` runs in migrations older than some columns: what a later version adds is written by a method of its own (`writeParts`).
- Every text says `quranWording`; when unsure, the tashkeel is kept (the author, 2026-12-09).

**Hadith**
- sunnah.com gives a second narration the **same number**: a hadith is known by book, number and `occurrence`. It writes `hasBooks` as «yes» / «no», and its copy sometimes puts a chapter's hadiths under its neighbour.
- Never link a commentary to a hadith by its number alone: it must fit the words or the place. In a key of al-Darimi or the Muwatta the last number is `hadith_section.number_in_book`, **not** `position`.
- The search is in memory (`HadithSearchIndex`, about 40 MB, 8 s at the start): the same in SQL took 4 – 6 s.

**The subjects and the Lives** (`topics.json`, `lives.json`: keys only, never a text)
- Read a chapter's hadiths before it is listed. Search a new subject's chapters for ayahs quoted without a mark and list them in `quoted`; an `opening` its chapters do not quote is refused.
- ⚠ **After every change of the subjects' chapters** run `python -X utf8 tools/check-topic-marks.py`, and with `--twins`; it ends with «0 left to correct».
- Rulers, penalties, greeting non-Muslims and nabidh stand in no subject (the author, R22, R24). A scholar's life is taken whole or left out.
- The **first** group of an event of the Seerah is its stage (the one with `from` and `to`); a group without them, as `battles`, is a list across the stages. A Companion is in a group only when a book we hold says so.
- **Who learnt from whom** (`teachers.json` → `life_teacher`): the places of the sentences only, `BOOK/chapter:item` and its words from – to; the sentence is cut from the book at import. A link is added when a book here states it, never from memory.
- ⚠ A book read again with its texts numbered otherwise moves the places `book/chapter:from-to`: read them again.
- ⚠ `LifeImport` and `TopicImport` build a column's name from the shelf's (`BOOK` + `_chapter_id`), and `BookPartRepository` a table's from `hisn_` or `book_`: a search for the full name does not find them.

**The dictionary and the meanings**
- **Never tie a meaning to an ayah by the root or the spelling alone**: measured, it shows another word's meaning. `WORD_MEANINGS_LOAD_ON_START=true` runs **after** the dictionary.
- **The encyclopedia of terms** (`/v1/terms`, `search/TermIndex`) is gathered in memory from the titles of seven books of terms; no table. `content/reviewed/terms.json` says which titles are no term.
- **What the books hold and nobody reads** (R36): `content/reviewed/dictionary-hidden.json`, numbers and places only. An entry left out never enters the database; a passage becomes «[غير ظاهر لتعارضه مع سياسات الموقع]» and its
  words leave the search. Another list is read at the next import, its own book alone. A book is read whole before it joins the terms, and the list is written by the private `dictionaries-read/write_hidden.py`, never by hand.
- The Quranic Arabic Corpus is used unchanged and named with its link; a root may be wrong, and a client says so. ⚠ The rights of the modern editions' tashkeel are settled before the public release.

**The Quran Foundation**: a filter names a group once with its ids together; a refused token starts again from a bootstrap (`asksForBootstrap()`); the page glyphs are checked against `mushaf_line` before they are kept.
The times of the words (`WordTimingSync` → `ayah_word_timing`): an ayah with all its words or not at all, in the time of the ayah's own file; where it is absent, play the ayah whole. Name quran-align (Collin Fair, CC BY 4.0) and the Quran Foundation beside them. **A copy is kept through Content Sync only.**

## Structure

```
build.gradle                 dependencies (why each one: comments), test tasks, Javadoc checks, JaCoCo
config/checkstyle/           checkstyle.xml (main: Javadoc everywhere) · checkstyle-test.xml (tests)
compose.yaml                 local PostgreSQL 18 — started by bootRun itself
tools/                       backup-db.ps1, restore-db.ps1: the local database's copy (docs/setup/database-backup.md); check-topic-marks.py: the ayah marks of the subjects
                             · run-backend.ps1: runs or restarts the backend without an IDE
Dockerfile                   build on JDK 25, run on JRE 25 as a non-root user
.github/workflows/ci.yml     build + unit tests + Javadoc checks · integration tests · OpenAPI contract check
docs/                        README.md (index) · api/openapi.yaml (generated) · database/ (every table and column)
                             · data-sources/ (every content file: origin, licence, SHA-256)
src/main/java/io/github/omarsherifsayed/tajweed/
  TajweedApplication.java
  general/                   shared by every module; never depends on business/
    config/                  AppProperties (tajweed.*), WebConfig (CORS, ETag), OpenApiConfig
    filter/                  SecurityHeadersFilter, RateLimitFilter (Bucket4j per IP, 429 RATE_LIMITED)
    i18n/                    SupportedLanguages (22), LocaleConfig (Accept-Language → locale), MessageService
    exception/               ErrorCode, BaseException, GlobalExceptionHandler
    schema/                  BaseResponse<T>
    audit/                   AbstractAuditingEntity (created_at, updated_at)
    content/                 ContentFiles: a content file with its SHA-256, for the migrations and the imports
  business/
    appinfo/                 GET /v1/app-info — controller · service (+ impl) · schema/response (Dto*) · mapper
    source/                  content_source: GET /v1/content-version (entity, repository, service, mapper)
    quran/                   surah, ayah: GET /v1/surahs, /v1/surahs/{n}/ayahs, /v1/surahs/{n}/ayahs/{a},
                             /v1/pages/{page} (its ayahs and its printed lines — mushaf_line), /v1/juzs (entity,
                             enums, repository + projections, services, mapper)
                             · GET /v1/quran-search — search/: ArabicSearchNormalizer (the one tidying function),
                             QuranSearchIndex (in memory, built on the first search), SurahNameMatcher (names, references)
    reciter/                 riwayah, reciter, recitation, recitation_surah, audio_source, ayah_timing, ayah_word_timing:
                             GET /v1/reciters, /v1/reciters/names, /v1/reciters/{id}, /v1/recitations/{id}, …/surahs/{n}/timings
                             · scheduler/: AudioSourceHealthChecker (one HEAD per source), AudioSourceHealthScheduler
                             (daily, ShedLock), AudioHealthProperties (tajweed.audio-health.*), WordTimingSync (Content Sync, 6 days)
                             · …/surahs/{n}/waveform — audio_waveform: client/ (SurahAudioReader: HTTP + ffmpeg, LoudnessMeter,
                             WaveformProperties: tajweed.waveform.*), service/impl/WaveformQueue (one file at a time)
    dictionary/              F52: GET /v1/dictionaries, /search?q=, /roots?letter=, /{book}/entries/{number} ·
                             client/DictionaryFileClient · scheduler/: DictionaryManifest, DictionaryImport (each file's SHA-256,
                             each book's count, then the book's rows in one transaction), DictionaryStartupImport (off by default),
                             DictionaryHiding (what is not shown)
                             · search/DictionaryWords — the one place that tidies a word, for the kept words and for the typed ones
                             · the words' roots: WordRootRetrievalController, scheduler/WordRootImport, search/CorpusWords (its alphabet)
                             (marks, hamza, ة/ه, ى/ي, «ال»); the title's words carry «^» in search_vector
    radio/                   radio_station, radio_stream: GET /v1/radios, /v1/radios/{id} · scheduler/:
                             RadioStreamHealthChecker (a GET, first 4 KB, up to three tries), daily with ShedLock
    meaning/                 F34: GET /v1/surahs/{n}/ayahs/{a}/meanings · scheduler/: WordMeaningManifest, WordMeaningSync
                             (QuranEnc, through translation/client), EntryAyahImport, WordMeaningStartup (off by default) · search/AyahPhrase
                             — a phrase in modern spelling found in the mushaf's
    translation/             §8.9: GET /v1/surahs/{n}/translations — every kept translation of the language, each with its
                             source: TranslationSync (the Quran Foundation's Content Sync) and QuranEncTranslationSync
                             (client/QuranEncClient, QuranEncProperties) from content/reviewed/translations.csv
    mosque/                  F46: GET /v1/mosques?cell= — OpenStreetMap's mosques by half-degree square, asked of Overpass
                             once per square (client/OverpassClient, OsmProperties) and kept in osm_mosque_cell /
                             osm_mosque; MosqueCell (the squares); © OpenStreetMap contributors, ODbL
    hadith/                  HadeethEnc: GET /v1/hadith-categories, …/{id}/hadiths, /v1/hadiths/{id} · client/
                             (HTTP interface on RestClient) · scheduler/HadeethEncSync (one request a second, 30 days)
                             sunnah.com: GET /v1/hadith-collections, …/{name}/books, …/books/{book}/hadiths ·
                             client/SunnahComClient (X-API-Key) · scheduler/SunnahComSync (4 / s, 4,500 a day, 25 days)
                             GET /v1/hadith-collections/search, …/names-of-allah, …/explanations/{key}, /v1/hadiths/search · search/
    adhkar/                  F12, F29: GET /v1/adhkar/chapters, …/chapters/{number}, /v1/adhkar/virtues — «حصن المسلم»
                             (repository/HisnRepository; the Quran passages from ayah.text_uthmani; sunnah.com's link and English)
    text/                    what every book shares, the hadiths and the subjects too: BookTexts (a printed text with its marks and
                             passages), repository/BookPartRepository, search/SearchWords (the words of a text as it is searched)
    book/                    F12, F23, F29, F38, F39, F54: GET /v1/books, …/{code}/chapters/{number}, …/search · repository/, search/BookSearchIndex
                             (every book, «حصن المسلم» too: HisnBook), content/BookContent (a book's checks and writing), scheduler/PrivateBookImport
    topic/                   F54: GET /v1/topics, …/names, …/{code}, …/{code}/stations/{position}, …/{code}/ayahs · scheduler/TopicImport
                             (the rows from content/reviewed/topics.json) · text/ExplanationWords
    life/                    F20, F21, F22, F51, F55: GET /v1/lives, …/names, …/{part}, …/{part}/{code}, …/passages/{surah}/{from}/{to} ·
                             scheduler/LifeImport (the rows from content/reviewed/lives.json)
    tafsir/                  GET /v1/tafsirs, /v1/surahs/{n}/ayahs/{a}/tafsirs · scheduler/TafsirSync (Content Sync, 6 days)
    source/                  … and content_sync (ContentSync: the state of every run-time sync), DtoCredit · client/QuranFoundationClient (OAuth2
                             client credentials, token cache), for the mushaf, the tafsirs and the translations
src/main/java/db/migration/  Java migrations that import content: V1_0_1__ImportQuranText (checksums, counts, insert),
                             V1_0_2__ImportQuranSearchText, V1_0_3__ImportMushafLines, V1_7_1__ImportHisnAlMuslim, V1_9_1__ImportDuas, V1_9_2__ImportNames; the repeatable catalogues
                             R__01_Reciters, R__02_Radios (every choice checked against the sources, every timing file
                             against the Tanzil ayah count; only the difference written); support/Catalogue (what they share)
src/main/resources/
  application.properties     every setting, with its environment variable
  db/migration/              V1_0_0__quran.sql, V1_1_0__reciter.sql, V1_2_0__radio.sql, V1_3_0__hadith.sql,
                             V1_4_0__tafsir_and_translation.sql, V1_5_0__mosque.sql, V1_6_0__sunnah_com.sql, V1_7_0__adhkar.sql,
                             V1_8_0__dictionary.sql, V1_9_0__books.sql, V1_10_0__hadith_books.sql, V1_11_0__topics.sql,
                             V1_12_0__lives.sql (gathered 2027-01-01; from the first deployment on, never edited)
  content/                   source files, byte for byte (-text in .gitattributes): tanzil/quran-uthmani.txt,
                             tanzil/quran-data.xml, tanzil/quran-simple.txt, tanzil/quran-simple-clean.txt,
                             reviewed/hizb-quarter-corrections.csv; mp3quran/ (catalogue, riwayat, 1,482 timing
                             files + SHA256SUMS), everyayah/recitations.js, reviewed/recitations.csv,
                             timing-exclusions.csv, audio-check.csv; hisn-almuslim/hisn-almuslim.json, books/*.json,
                             reviewed/hisn-repeat-counts.csv — docs/data-sources/README.md
  i18n/                      messages.properties (Arabic, default) + messages_<code>.properties × 21
src/bundle/java/…            the phones' Quran bundle (QuranBundleBuilder): a build tool with its own source set,
                             so its SQLite driver never enters the application — ./gradlew quranBundle
src/test/java/…              mirrors main; ArchitectureTest; ApplicationIntegrationTest (tag integration)
```

## Conventions — with the real code as the example

- **A module** = `business/<module>/` with `controller/<Entity>RetrievalController`, `service/<Entity>RetrievalService`
  (interface) + `service/impl/<Entity>RetrievalServiceImpl`, `repository/`, `entity/`, `schema/request/Req*`,
  `schema/response/Dto*` (records), `mapper/<Entity>Mapper` (`final`, static methods), `enums/`, `constant/`,
  `scheduler/`. The model: `business/appinfo/`.
- **Controller**: path, status and headers only. Example `AppInfoRetrievalController`: `@RequestMapping("/v1/app-info")`,
  takes the request's `Locale`, returns `ResponseEntity<BaseResponse<Dto…>>` with `Cache-Control` and
  `Vary: Accept-Language`. Content that can change without a migration (a private book, a synced collection) takes `HttpCaching.REVISED`, never a day: a client
  would go on showing the old list (found by the author, 2026-12-28).
- **A list counts once for all its lines** (2027-01-01): one grouped query joined to the rows, never a query for each row. Example
  `BookRepository.CHAPTERS`, `TopicRepository.countHadiths`; the three slow lists were slow for this alone.
- **The SQL has one place** (2027-01-01, `ArchitectureTest`): what is read is asked for in `repository/`, by Spring Data for a simple table of ours or by a class with `JdbcTemplate` that returns records
  (`HisnRepository`, `SunnahRepository`); a service, a search index and a text tool hold none. An import or a sync keeps its writing beside its checks, in `scheduler/`. A long text is handed on as it is read (`HadithSearchRepository`).
- **Every answer is a `BaseResponse<T>`** (`success`, `code`, `message` in the request's language, `data`). No time
  stamp in the body: equal content gives an equal body, so the `ETag` works (a repeated request answers `304`).
- **Errors**: throw `new BaseException(ErrorCode.X)`; `GlobalExceptionHandler` answers with the code's status and its
  message in the request's language. A new code: add it to `ErrorCode` with its key, and the key to all 22 files.
  Codes are never renamed (the clients depend on them). Unknown path → `404 NOT_FOUND_PATH`; wrong method →
  `405 METHOD_NOT_ALLOWED`; bad input → `400 INVALID_REQUEST`; limit → `429 RATE_LIMITED`; anything else is logged
  in full and answered `500 INTERNAL_ERROR` without details.
- **Languages**: `Accept-Language` → one of the 22 (`SupportedLanguages`), region ignored (`zh-CN` → `zh`), otherwise
  Arabic. Texts only from `MessageService` / the message files.
- **Injection**: constructor injection with Lombok `@RequiredArgsConstructor`; no `@Autowired` fields in `src/main`.
- **Database**: the schema only through Flyway; `spring.jpa.hibernate.ddl-auto=validate`; an applied migration is never
  edited; every table has `pk_id` and the audit columns; every constraint is named. Content of Quran Foundation and
  Dorar is **never** committed or stored beyond their terms (parent §5, §7.1, §8.14).
- **Content import**: a Flyway **Java** migration in `db.migration` reads the files of `src/main/resources/content/`,
  verifies each SHA-256 against a constant, checks every count, and only then inserts — the text as written, never
  edited (see `V1_0_1__ImportQuranText`). **Catalogues that change (reciters, radios) are repeatable migrations**
  (`R__…`, since 2026-12-01): their files' SHA-256 in `content/reviewed/catalogue.sha256` (`./gradlew catalogueSums`),
  run again when it changes, writing only the difference; ids come from the files and are never reused. Adding a
  reciter is rows in `recitations.csv` (with its checks), never a new migration. Content entities are `@Immutable`; the code never writes them. A reviewed
  correction is a data file with its evidence (`content/reviewed/`), never a hidden `if` in code.
- **Search** (parent `AGENTS.md` §8.1): the displayed text is never tidied or searched; only the search text is,
  through `ArabicSearchNormalizer` alone — NFC; tatweel and the annotation signs U+06D6 – U+06ED removed;
  أ إ آ ٱ → ا; ى → ي; ة → ه; without tashkeel every mark removed, with tashkeel kept; spaces collapsed. A match is the
  tidied query inside the tidied ayah. `src/test/resources/search/reference-queries.csv` holds ten queries with
  their counts, computed by an independent implementation; the clients will run the same list. Changing a rule
  means changing that file too, with the reason.
- **Recitations** (parent `AGENTS.md` §6.7, §7.3; the author, 2026-11-22): every recitation says its riwayah
  plainly (`DtoRiwayah`: mp3quran's name, the rawi and the qari taken from it, `matchesDisplayedText`); one that is not
  Hafs is `listeningOnly` — played, never followed or highlighted over the Hafs text. Timings only for Hafs. Labels
  and names are the sources' own. An EveryAyah folder is a fallback of an mp3quran recitation only when measured to be
  the same recording (`docs/data-sources/README.md`); otherwise it is its own recitation. `download_allowed` is false
  for every source until its owner allows offline downloads in writing (F28).
- **Run-time state is kept apart from content**: `audio_source_check` (written by the health check) is the one table
  the code writes; the content tables stay `@Immutable`.
- **Content fetched at run time** (HadeethEnc, the Quran Foundation — parent `AGENTS.md` §5): a sync class in the
  module's `scheduler/` writes it with `JdbcTemplate` (`insert … on conflict do update`, one row at a time), its state in
  `content_sync`; the entities stay `@Immutable` for reading. **Nothing they send is ever written into a file of this
  repository** — tests use a local `HttpServer` with placeholder texts marked «TEST ONLY». A broken or incomplete answer
  is refused and the stored content kept. Credentials only from the environment, never logged; `./gradlew liveTest`
  (tag `live`) is the only test that calls the real APIs, by hand, and prints counts only.
- **The phones' Quran bundle** (`src/bundle`, `QuranBundleBuilder`): SQLite tables with the server's column names,
  filled by running `V1_1_1__ImportQuranText` and `V1_2_1__ImportQuranSearchText` on them, then checked against the
  Tanzil files line by line; reproducible (the audit dates are the newest source's date, not the clock). A change to
  those tables means a change here too, and `SCHEMA_VERSION` raised. Part of `./gradlew build`; CI keeps it as the
  artifact `quran-bundle`.
- **The clients' contract** is `docs/api/openapi.yaml` (generated) plus `docs/api/client-guide.md` (how to use it) —
  a change of behaviour updates the guide in the same commit.
- **Every Quran answer carries `textSource`** (Tanzil's name and link — its licence requires them to be shown).
- **Logs**: identifiers and timings, never request bodies, secrets or IP addresses.
- **Tests**: given / when / then; class Javadoc + `@DisplayName`; unit tests need no database or network; integration
  tests are tagged `integration` and use `TestcontainersConfiguration` — **one** PostgreSQL 18 for the whole run
  (since 2026-12-01; every Spring context shares it, so the imports run once: ~4 minutes instead of ~9); a sync test
  writes only its own tables.
- **Architecture rules** (`ArchitectureTest`, every build): `general` never depends on `business`; controllers never
  touch repositories or entities; nothing outside `service.impl` uses an implementation; REST controllers live in
  `controller` and end in `Controller`; entities live in `entity`; mappers are `final`; **no two modules use each other, directly or
  through others** (what two of them share goes to a module of its own, as `text`); nothing that runs uses a migration; SQL only in `repository/` and `scheduler/`.
- **One name for one thing** (the author, 2027-01-01): the table, the module, the address, the answer and the web's folder carry the same word. What
  serves every book is named `Book…`, never after the first book that needed it; two answers never have one name (the contract would show one of them).

## Build, test, run (details for people: `README.md`)

On this machine the environment needs two adjustments before Gradle (checked 2026-11-21): `JAVA_HOME` must point to
JDK 25 (`C:\Program Files\Java\jdk-25.0.5.1`), and a short temporary folder avoids a Gradle daemon failure with the
long default `%TEMP%`. ⚠ 2026-12-08: when Gradle fails with «Unable to establish loopback connection», Java cannot
make its AF_UNIX pipe under the user's `%TEMP%` — `JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=C:/tmp"` fixes it:

```bash
mkdir -p /c/gtmp
export JAVA_HOME="C:\Program Files\Java\jdk-25.0.5.1" TEMP='C:\gtmp' TMP='C:\gtmp'
./gradlew build jacocoTestReport   # compile, unit tests, Checkstyle (Javadoc), Javadoc tool, coverage report
./gradlew integrationTest          # PostgreSQL 18 in Docker; also rewrites docs/api/openapi.yaml
./gradlew bootRun                  # local run; starts compose.yaml's PostgreSQL by itself (Docker Desktop running)
```

**The agent runs and restarts the author's backend (the author, 2026-12-25)**; he no longer does it from IntelliJ, and is often away from the
computer. `tools/run-backend.ps1` builds, stops the running copy of this backend only, and runs the new one from its own copy of the jar; a build
that fails leaves the running one. Started as a background task of the session, with the two settings above and
`JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:/tmp`; afterwards `GET /v1/dictionaries` answers 200. After a restart of the computer it is started again.

Commit `docs/api/openapi.yaml` whenever `integrationTest` changes it — CI fails when the committed file is out of date.

## Settings

Every variable, its meaning and its default: [`docs/setup/settings.md`](docs/setup/settings.md). No secret is ever in a file.
