# AGENTS.md — tajweed-backend

> **State (2026-11-21): phase 1 started.** Scaffold (`P0-07`) + the **`quran` module**: the Tanzil Uthmani text and
> metadata imported byte for byte after checksum and count checks (6,236 ayahs, 604 pages, 30 juz, 240 quarters with
> the reviewed 15:49 correction), served by `/v1/surahs`, `/v1/pages/{page}`, `/v1/juzs`; the `source` module with
> `GET /v1/content-version`; **Quran search** (F16): Tanzil «Simple» and «Simple (Clean)» imported verbatim as the
> search text, `GET /v1/quran-search`; **the `reciter` module** (2026-11-22): 13 reciters, 37 recitations (27 from
> mp3quran, 10 EveryAyah folders), each riwayah said plainly (non-Hafs = listening only), 8,926 audio files checked,
> 74,977 ayah timings, a daily health check of the sources (ShedLock). 90 tests green. **2026-11-22: the phase 1 contract** — `docs/api/client-guide.md` — and
> **the phones' Quran bundle** (`./gradlew quranBundle`, SQLite written by the import migrations themselves).
> **2026-11-22 (the author: «ابدأ فيها», «اعمله»)**: recitation 38 — EveryAyah's «Hudhaify», identified by the author as
> Ali al-Hudhaifi; **the `radio` module** (133 stations, recitation only, daily stream check); **the `hadith` module** —
> HadeethEnc fetched into the database and refreshed (never in a file); **the `tafsir` module** — the Quran
> Foundation's Content Sync, keys only from the environment; `content_sync`. 97 tests green. Next: the author's keys →
> `./gradlew liveTest`; then the web scaffold (`P0-08`). **2026-11-26 (the author approved the table): the printed
> mushaf's lines** — `mushaf_line` (1.7.0 / 1.7.1): the 604 pages of the 1405H mushaf line by line, as positions in
> the Tanzil text (the line breaks from the DigitalKhatt layout, MIT; every Tanzil word matched and placed once), in
> `/v1/pages/{page}` (`lines`, `layoutSource`). **2026-11-27 (the author approved the table): the King Fahd letter
> shapes** — `qf_mushaf_word` (1.8.0), filled by `QfMushafSync` from the Quran Foundation's Content Sync
> (`mushafs:2`, QCF V1 = the 1405H print), checked against `mushaf_line` before it is stored; `/v1/pages/{page}`
> gives `qcf` (glyphs by line, the basmala, the credit). `QF_SYNC_ON_START=true` runs the due syncs when the
> application starts (a new database). **2026-11-29 (the author approved the tables): nearby mosques** — module
> `mosque`, `osm_mosque_cell` / `osm_mosque` (1.9.0), `GET /v1/mosques?cell=` (OpenStreetMap by half-degree square,
> asked once and kept 30 days); **surah name meanings** in the request's language from the Quran Foundation's chapters
> (`nameMeaning`, kept in memory a day); the hadith list carries its Arabic `grade`. 109 tests green. **2026-12-01 (the
> author approved the tables): the translations of the meanings** — module `translation`, `translation` /
> `translation_text` (1.10.0), `TranslationSync` (Content Sync, `content/reviewed/translations.csv`),
> `GET /v1/surahs/{n}/translation` with the source; the search's small alef and Latin ee / oo. 111 tests green.
> **2026-12-01 (the author's reciters)**: migration 1.11.1 adds 9 reciters and 13 recitations
> (`content/reviewed/recitations-2026-12-01.csv`, its audio check and 570 timing files) with the first import's
> checks — 22 reciters, 51 recitations. 112 tests green. Then 1.11.2 (the same class, its own files —
> `V1_11_1__AddReciters` takes them in a protected constructor): Ahmed Amer and Mustafa Ismail — 24 reciters,
> 54 recitations. 113 tests green. **Squashed the same day** (the author's decision): six schema files, three Quran
> imports, the repeatable `R__01_Reciters` / `R__02_Radios`; schema and data compared with the earlier database —
> identical; one shared test container; 115 tests green. Before the squash, 1.11.3 — the 24 reciters the author accepted (other riwayat listening
> only, a missing riwayah added, four timing exclusions): 48 reciters, 95 recitations. 114 tests green.
> **2026-12-07 (the author: all the rest)**: every other complete mp3quran moshaf, rows 96 – 244 of `recitations.csv`
> (113 Hafs, 36 other riwayat listening only; 16,986 audio files and 7,296 timing files checked, 6 surahs excluded);
> `labelAfterRiwayah` accepts four labels written a little differently, `rawiAndQari` the riwayah «قراءة يعقوب الحضرمي
> بروايتي رويس وروح» and a way (طريق) after the qari: 176 reciters, 244 recitations. 119 tests green.
> **2026-12-07, later (the author: «ضيفها عادي», «ضيف كل الكتب», the tables approved)**: the incomplete moshafs (group C),
> rows 245 – 322 — 78 recitations, 65 new reciters (3,910 audio files and 220 timing files checked, none excluded);
> then the three moshafs held for the author (mp3quran 183 – 185, women reciters) added on his yes, rows 323 – 325:
> 244 reciters, 325 recitations. **sunnah.com's collections**: migration
> 1.6.0 (nine `sunnah_*` tables, `content_sync` status `PAUSED`), `SunnahComSync` (every collection, every language the
> API gives, 4 requests a second, 4,500 a day, refreshed after 25 days, resumes the next day), `/v1/hadith-collections`. sunnah.com writes `hasBooks` / `hasChapters` as «yes» / «no» — read by `SunnahComSync.flag`
> (found with the real key, 2026-12-07).
> **2026-12-08 (the author: «Approved, build it»): the adhkar — «حصن المسلم»** (F12, F29): migration 1.7.0 (five
> `hisn_*` tables) and `V1_7_1__ImportHisnAlMuslim` (the book's text rebuilt from the official PDF's glyph names,
> `content/hisn-almuslim/hisn-almuslim.json`, and the reviewed counts, after their SHA-256 and every count); module
> `adhkar` — `/v1/adhkar/chapters`, `/v1/adhkar/chapters/{number}`, `/v1/adhkar/virtues`; the Quran inside the book
> always from Tanzil (`hisn_quran_passage`), never from the book's letters. 47 integration tests green.
> **2026-12-09 (the author: «لو في شيء مش متأكد فيه تشكل أو لا سيبه بالتشكيل»):** every `DtoBookText` says
> `quranWording` — whether the text or a footnote holds four words in a row of one ayah outside ﴿ ﴾, ( ), { }
> (`quran/search/QuranWording`, built once from `ayah_search_text`'s «Simple (Clean)»); a client never hides the
> tashkeel of such a text. 62 of the 267 adhkar, the same as an independent scan (`QuranWordingTest`). No schema change.
> **2026-12-18 (the author: «لو موجودة في مكانين … أعرض الاثنين ومع كل واحده هاتعرض المصدر بتاعها», the columns
> approved): the translations from two sources** — migration 1.8.0 (`translation`: `source_key`, `quranenc_key`,
> `source_version`, `source_updated_at`, `checked_at`, provider `QURANENC`; `translation_text.footnotes`);
> `QuranEncTranslationSync` (QuranEnc's API, as IslamHouse asked on 2026-12-15: the list of versions daily, a whole
> translation fetched only when new or changed, 6,236 ayahs checked; `QURANENC_SYNC_ON_START=true` before every
> release); the reviewed list gains `provider,source_key,name` and 20 QuranEnc rows (Italian and Korean new);
> `GET /v1/surahs/{n}/translations` replaces `/translation` — every translation of the language, each with its source,
> version and footnotes. The Quran Foundation's sync now removes only its own rows.
> **2026-12-25 (the table approved on 2026-12-11): the seek bar's loudness** — `audio_waveform` (1.9.0), filled only for the surahs that are
> played: `SurahAudioReader` passes mp3quran's file to **ffmpeg** (a separate program) as it arrives and keeps one byte per tenth of a second, never
> the sound; `WaveformQueue` reads one file at a time (`WAVEFORM_PARALLEL`). `GET /v1/recitations/{id}/surahs/{n}/waveform`: `READY`, `COMPUTING` (202) or `UNAVAILABLE`.
> **2026-12-25 (the tables approved the same day): the Arabic dictionary (F52)** — module `dictionary`, `dictionary` / `dictionary_entry` /
> `dictionary_entry_root` (1.10.0, 1.11.0): 52 books in five kinds (`DictionaryCategory`), 250,132 entries, read once from khizanat-almaajim's files at one commit
> (`content/reviewed/dictionaries.json`: names, counts, SHA-256, **never a text**) with `DICTIONARY_IMPORT_ON_START=true`. Inside the texts, entries of
> the root a word may come from are first (`DictionaryWords.likelyRoots`: «غفار» → «غفر»), only where such an entry has the word. ⚠ The rights of the
> modern editions' tashkeel are settled before the public release (`tajweed-docs/docs/plan/dictionary-plan.md`).
> **2026-12-26 (the table approved the same day): from a word of an ayah to the dictionary** — `ayah_word_root` (1.12.0), positions only: the Quran's text is
> not touched. `WordRootImport` reads the Quranic Arabic Corpus 0.4, **unchanged** (its terms), with `WORD_ROOTS_IMPORT_ON_START=true`: the SHA-256, the
> letters of every word beside ours, and the counts of `content/reviewed/word-roots.json` must agree, or nothing is kept. The file never enters a
> repository. `GET /v1/surahs/{s}/ayahs/{a}/roots` (المفردات first) and `GET /v1/dictionaries/{book}/entries/{number}/ayahs`. ⚠ A root may be wrong (99% by
> the corpus's own words): a client says so, with the name and the link of the corpus.
> **2026-12-26 (both tables approved the same day): the meanings of an ayah's words (F34)** — module `meaning` (`study` until 2027-01-01), 1.13.0. `ayah_word_meaning`: QuranEnc's «معاني
> الكلمات» under each ayah, as received (`WordMeaningSync`; asked again when 30 days old). `dictionary_entry_ayah`: the ayah of 3,384 entries of ابن قتيبة,
> found by the surah and number of the entry's chapter **and** its phrase in that very ayah (`EntryAyahImport`, `AyahPhrase`); what is not found gets none. **Never
> tie a meaning to an ayah by the root or the spelling alone**: measured, it shows another word's meaning. `WORD_MEANINGS_LOAD_ON_START=true` fills both,
> **after** the dictionary, and again whenever the dictionary is read again (the places go with its entries). The version is shown only while the text's
> checksum is the reviewed one (`content/reviewed/word-meanings.json`). `GET /v1/surahs/{s}/ayahs/{a}/meanings`.
> **2026-12-26 (approved the same day): the duas and the ruqyah (F23, F38)** — module `book` (`dua` until 2027-01-01), five tables `book_*` and `V1_9_1__ImportDuas` from
> `content/books/*.json`; what they share with the adhkar (marks, passages, the words of the Quran) moved to `text/BookTexts`. A text is corrected only
> in its file, with a row in its `corrections`, then its SHA-256 in the import and a migration that rewrites the texts that differ, for the databases that hold it (as `V1_14_2__CorrectDuas` did, in the history of Git). The tests' database allows 300 connections: more than ten contexts hold ten each.
> **2026-12-26 (approved the same day): the Names of Allah (F39)** — `book_name_of_allah`, the kind `NAMES` and `V1_9_2__ImportNames`, which uses the checks and
> the writing of `V1_9_1__ImportDuas`.
> **2026-12-26 (approved the same day): the hadith whole and searched (F13)** — 1.16.0: sunnah.com gives a second narration the **same number**, so
> `sunnah_hadith` is unique by book, number and `occurrence` (before, the second was dropped); a book answered empty though the API counts hadiths in it is asked
> for again, and fewer stored than counted is logged. `hadith/search/HadithSearchIndex` searches every hadith **in memory** (one byte a letter, about 40 MB,
> 8 s to read at the start): the same search in SQL took 4 – 6 s. `HadithNames` cuts the Names of Allah out of the narrations of al-Tirmidhi and Ibn Majah when asked:
> the lists are sunnah.com's text, so they are **never in a file here**.
> **2026-12-27 (approved the same day): the Names of Allah in two more books (F39)** — 1.17.0 (a page may be empty in `book_chapter` and `book_item`; a Name's number
> goes to 100). al-Zajjaj and al-Khattabi are OpenITI's text (CC BY-NC-SA 4.0): **never in a file here**. `book/scheduler/PrivateBookImport` (`NameBookImport` before 1.18.0) reads them once at start from the
> private folder `NAME_BOOKS_FOLDER`, each after its SHA-256; empty: nothing is read, and the web does not offer them. A corrected file needs its new SHA-256 there: the book is
> then replaced whole and keeps its number, so its place among the books. The checks and the writing of a book are in `book/content/BookContent`, for the migrations and this import. `content_source.licence` holds 100 letters.
> **2026-12-27 (approved the same day): the adhkar in a second book (F12)** — 1.18.0 (the kind `ADHKAR`; `book_chapter.part`, the part of the book a chapter stands in, null for
> none). al-Nawawi's «الأذكار» is read by `PrivateBookImport` like the two books of the Names: **never in a file here**. `BookContent.write` runs in migrations older than `part`: what
> a later version adds is written by a method of its own (`writeParts`). «حصن المسلم» keeps its `hisn_*` tables. `book/search/BookSearchIndex` searches the texts of both in
> memory with the rules of the hadith search (`SearchWords`); it is read again when a book's checksum changes.
> **2026-12-27 (approved the same day): Malik's Muwatta and al-Darimi (F13)** — 1.19.0 (`hadith_*`, apart from sunnah.com's `sunnah_*`). OpenITI's text again: **never in a file here**;
> `hadith/scheduler/HadithBookImport` reads them from `NAME_BOOKS_FOLDER`. They are served as two more collections of `/v1/hadith-collections` (`HadithBookReader`): `edition` is not null, the
> introduction is book `0`, a hadith may have no number, no grade is given, and `texts[].quran` holds the passages of the plain text. `HadithSearchIndex` holds them beside sunnah.com's (`Place.own`: whose key it is) and reads again when a file changes.
> **2026-12-27 (approved the same day): «الطب النبوي» beside the ruqyah (F38) and Ibn Kathir's «فضائل القرآن» among the virtues (F29)** — 1.20.0 (only the kind `VIRTUES`). Read by
> `PrivateBookImport`: **never in a file here**. `BookSearchIndex` now holds the texts of every `book`, each search staying in one kind (`GET /v1/books/search?kind=`); a book's headings
> (`§ `) are no texts, a chapter's own text is one. `GET /v1/hadiths/search` takes several `category`. No line of ours stands beside a book's words.
> **2026-12-27: Ibn Taymiyyah's «الكلم الطيب» among the adhkar (F12) and al-Bayhaqi's «الدعوات الكبير» among the duas (F23)** — no migration: a book of a kind already there is a file in the
> private folder and an entry of `PrivateBookImport.BOOKS`. `KALIM_TAYYIB` has no numbers; `DAWAT_KABIR` has no page beside its items and at some chapters none.
> **The same day: al-Nasa'i's «فضائل القرآن» among the virtues (F29)**, beside Ibn Kathir's: `FADAIL_NASAI`, the «كتاب فضائل القرآن» of his «السنن الكبرى», its hadiths with the numbers of that edition
> (7922 – 8047).
> **The same day: al-Nasa'i's «عمل اليوم والليلة» among the adhkar (F12)**: `YAWM_NASAI`, from the same work (9743 – 10913). An item of the file may carry `numberTo`, when the edition prints one text
> under two numbers; it is checked, not stored.
> **2026-12-28: Ibn al-Sunni's «عمل اليوم والليلة» among the adhkar (F12)**: `YAWM_SUNNI`, a book of the same title, so a client shows the author.
> An item without a number may carry `numberTo` too: its place in the numbering when the copies of the edition do not agree on it (218 and 219); no number is stored.

> **2026-12-28 · F12 (ChatGPT)** — `WABIL_SAYYIB` adds Ibn al-Qayyim’s «الوابل الصيب» to the private adhkar books. Its opening treatise and later chapters use source order, part titles and unnumbered paragraphs. No migration.

> **2026-12-29: al-Tabarani's «الدعاء» among the duas (F23)** — `DUA_TABARANI`, 2,251 hadiths, the longest private book of this kind. No migration.

> **The same day: al-Nawawi's «التبيان في آداب حملة القرآن» among the virtues (F29)** — `TIBYAN_NAWAWI`, 122 chapters of prose without numbers. No migration.

> **The same day: «أبواب العلم» (F54), module `business/topic`, 1.21.0** (six tables, approved by the author). `content/reviewed/topics.json` holds **keys only** — collection, book
> and chapter, never a text — and the words looked for in «التفسير الميسر». `TopicImport` writes the rows again at every start, after the books, and once a day (`TOPICS_CRON`): an import of a
> book replaces its chapters, so the rows would go with them. A key without a chapter is logged and left out; an opening its chapters do not quote is refused. Only `REVIEWED` subjects are served.

> **Then five books on death and the hereafter** (1.22.0, approved by the author: only the kind `KNOWLEDGE`; [session](../tajweed-docs/docs/sessions/2026-12-29-books-of-the-hereafter.md)): `BATH_NUSHUR`, `TADHKIRA`, `HADI_ARWAH`, `TAKHWIF_NAR`,
> `AHWAL_QUBUR`, from the private folder. A key of **two** parts in `topics.json` (`TADHKIRA/114`) is a chapter of such a book: it stands after the books of hadith, by the years the authors died
> in, and is served by its title (`scholars`). The ayahs quoted in it are not added to the station's. For the library ([session](../tajweed-docs/docs/sessions/2026-12-29-library.md)) `kind` may be left out of
> `GET /v1/books/search`: every book is searched, «حصن المسلم» among them.

> **Then prayer, the fourth subject** ([session](../tajweed-docs/docs/sessions/2026-12-29-prayer.md)): only `topics.json` changed. Before a chapter is listed its hadiths are read: sunnah.com's copy sometimes puts a
> chapter's hadiths under its neighbour (`bukhari/65/2.42`), and a page of a station opens with the first of them.

> **Then the heavens, the fifth** ([session](../tajweed-docs/docs/sessions/2026-12-29-heavens.md)). ⚠ Sunnah.com's marks sometimes name another ayah than the one written: `marks` of `topics.json` corrects them, and
> `python -X utf8 tools/check-topic-marks.py` finds them. **Run it after every change of the subjects' chapters**; it ends with «0 left to correct».

> **Then three books on the Prophet ﷺ and the prophets** (2026-12-30, [session](../tajweed-docs/docs/sessions/2026-12-30-books-of-the-prophets.md)): `SIRA_IBN_HISHAM`, `ZAD_MAAD` (1,037 chapters; `part` is the volume), `QISAS_ANBIYA`, of the kind
> `KNOWLEDGE`, from the private folder, and 42 of their chapters in the subjects. No table or endpoint changed. **Then al-Suyuti's history**
> (2026-12-30, [session](../tajweed-docs/docs/sessions/2026-12-30-tarikh-khulafa.md)): `TARIKH_KHULAFA`, the same way; 68 of its chapters stand in `lives.json` under
> the four caliphs, al-Hasan, Mu'awiyah and Ibn al-Zubayr. None of its chapters is about one of the five subjects.
> **Then fifteen books of biographies** (2026-12-30, [session](../tajweed-docs/docs/sessions/2026-12-30-sciences-scholars.md)): the lives of 35 scholars of the other sciences, not the
> whole books; their titles say «تراجم مختارة». A life is taken whole or left out. The scholar's chapters in `lives.json` are in the order their authors died.
> **Their own books** (2026-12-30, [session](../tajweed-docs/docs/sessions/2026-12-30-khwarizmi-idrisi.md)): `JABR_KHWARIZMI`, from Wikisource, so its licence line is another one (`WIKISOURCE`), and `NUZHAT_IDRISI`. A scholar's
> own books are the `books` of his line in `lives.json`. Figures and maps are not here: they are files of the web, beside the text's place.
> **What left the application** (2026-12-30, the author, [session](../tajweed-docs/docs/sessions/2026-12-30-sunni-only-review.md)): no Shia author or scholar, nothing that encourages wine. A book removed from `PrivateBookImport.BOOKS` or from `dictionaries.json`
> stays in a database until its code is in the `GONE` of `PrivateBookImport` or `DictionaryImport`: each start then deletes it. `HUSN_MUHADARA` joined, and the lives are now of 33 scholars.
> **A hidden passage** (R23, [session](../tajweed-docs/docs/sessions/2026-12-30-nuzhat-whole.md)): «[غير ظاهر لتعارضه مع سياسات الموقع]» stands in the text of a book's file in place of an ugly passage, only in the books of `HIDES` in `PrivateBookImport` (science, geography, medicine; now
> `NUZHAT_IDRISI`, `TASHRIH_NAFIS` and `BULDAN_YAQUT`, 84 chosen entries of «معجم البلدان», [session](../tajweed-docs/docs/sessions/2026-12-31-buldan-cleaned.md)). A file of any other book that holds it is refused: a religious book is whole or absent.
> **«المناظر» and three subjects** (2026-12-30, [session](../tajweed-docs/docs/sessions/2026-12-30-manazir-lands.md)): `MANAZIR_HAYTHAM` from the private folder; `earth`, `trade` and `lands` in `topics.json`. The texts of a book's file are numbered again in each
> chapter. An ayah al-Bukhari quotes without a mark is given in the station's `quoted`; without it an `opening` is refused with a warning. A station may have scholars' chapters alone.
> **Some texts of a chapter in a station** (2026-12-30, 1.24.0, approved by the author, [session](../tajweed-docs/docs/sessions/2026-12-30-topic-texts.md)): `topic_station_chapter.item_from`, `item_to`, both null for the whole chapter. In
> `topics.json` they follow a colon: `NUZHAT_IDRISI/5:11-12`, or `NUZHAT_IDRISI/9:3` for one text; only for the scholars' books, and texts the chapter lacks are left out with a warning. A station answers with them and with the first words
> (`DtoTopicScholarPlace`, `OpeningWords`). ⚠ A book read again with its texts numbered otherwise moves them: read the places again.
> **Two more subjects** (2026-12-31, [session](../tajweed-docs/docs/sessions/2026-12-31-tashrih-human-medicine.md)): `human` and `medicine`. ⚠ In a key of al-Darimi or the Muwatta (`SUNAN_DARIMI/20/79`) the last number is
> `hadith_section.number_in_book`, **not** `position`: with the other one the page opens another chapter and nothing warns. Six keys were wrong so; compare the title of every such key before a commit.
>
> **Then four subjects of the heart and of character** (2026-12-31, [session](../tajweed-docs/docs/sessions/2026-12-31-jami-ulum-heart.md)): `intention`, `repentance`, `zuhd`, `character`, and the private book `JAMI_ULUM`. ⚠ The opening
> words of al-Bukhari's chapters quote ayahs that sunnah.com does not mark: search a new subject's chapters for them and list them in the station's `quoted`. «الصبر والشكر» (`patience`) was added after them the same way. «حفظ اللسان» (`tongue`) then took six stations out of `character` and thirteen new ones ([session](../tajweed-docs/docs/sessions/2026-12-31-tongue-enemy.md)). «السلام والاستئذان» (`greeting`), 24 stations, followed ([session](../tajweed-docs/docs/sessions/2026-12-31-kabair-greeting.md)). «تلاوة القرآن وتجويده» (`recitation`), 21 stations, and the private book `KABAIR_DHAHABI` came next
> ([session](../tajweed-docs/docs/sessions/2026-12-31-recitation-search.md)). `BookContent` accepts a book whose own numbers skip one: «الكبائر» has no 292 and no 317, in the print itself. ⚠ Its chapters on rulers stand in no subject (the author). «العلم وفضله» (`learning`), 24 stations, and «بر الوالدين وصلة الرحم» (`kinship`), 23,
> followed ([session](../tajweed-docs/docs/sessions/2026-12-31-knowledge-kin-tv.md)). A book's introduction has no number: its key is 0 (`SUNAN_DARIMI/0/32`). A subject's opening ayah must be quoted in one of its chapters, or it is not shown (the log warns). «الذكر والدعاء»
> (`remembrance`), 30 stations, and «الصيام ورمضان» (`fasting`), 39, followed ([session](../tajweed-docs/docs/sessions/2026-12-31-remembrance-explanations.md)). The passages on penalties and on greeting non-Muslims stand in no subject (R24).
> **Then the last eight approved** (2027-01-01, [session](../tajweed-docs/docs/sessions/2027-01-01-second-commentaries-subjects.md)): `charity`, `hajj`, `funerals`, `sickness`, `food`, `sleep`, `travel`, `revelation`; thirty subjects, 742 stations.
> A subject may have no opening ayah (`sleep`). The chapters on nabidh and its vessels stand in no subject (R22).
> `purification`, `friday` and `night-prayer` followed ([session](../tajweed-docs/docs/sessions/2027-01-01-purity-friday-night.md)); thirty-three subjects, 923 stations. ⚠ The check of the marks does not see a
> wrong one between two ayahs that begin alike (2:164, 3:190): run it with `--twins` too and read what it lists.

> **2027-01-01 (approved the same day): the books' tables are named after what they hold** — `dua_*` is `book_*`, `/v1/duas/books` is `/v1/books`, the module `dua` is `book`, and Flyway's 34 versioned
> migrations are 19 ([the plan](../tajweed-docs/docs/plan/book-tables-plan.md)). The numbers of migrations in the notes above and below (1.14.0, 1.25.0 …) are those of before. An older database or copy:
> `docs/database/upgrades/2027-01-01-books.sql`. ⚠ `LifeImport` and `TopicImport` build a column's name from the shelf's (`BOOK` + `_chapter_id`), and the search of the adhkar makes the books' queries out of
> those of `hisn_*`: a search for the full name of a table does not find them.

> **An explanation under every hadith** (F13, 1.25.0, 2026-12-31, [session](../tajweed-docs/docs/sessions/2026-12-31-hadith-explanations.md)): a hadith's `explained` is the key of
> `GET /v1/hadith-collections/explanations/{key}`: HadeethEnc's short explanation, joined by the words alone (`SameHadith`: every three words that follow each other), then the scholars'
> commentaries (`HadithCommentaryImport`), named in `commentaries` of the list of collections. Each of the six books has two, by the years their authors died. ⚠ A new file of a commentary is made with the private tool `sharh_make.py` (the second ones: `sharh_second.py`) and compared with scanned prints (`scan_cmp.py`, `scan_apply.py`); the print puts a
> number in the middle of a sentence at times, and the tool makes the sentence whole again. Never link a passage by its number alone: it must fit the hadith's words or its place.

> **Then «السير»** (F20, F55, F22, F21, F51; 1.23.0, 2026-12-30): `business/life/`, eight tables written from `content/reviewed/lives.json` by
> `LifeImport` at the start and every day, like the subjects. The file holds names, keys and the few words of a date, never a text; the
> date words must stand in the chapter named. `ChapterKeys` (a key of a chapter → its row) and `PassageRetrievalService` (ayahs with their
> explanation) are shared with `topic/`. The hadiths that touch what happened between the Companions are shown whole with their sources (the author, 2026-12-30).

## Read first

This repository is one of five. The product's scope, the binding rules (correct data only, no advertisements, no
login, 22 languages), the decisions and the task list live in the **parent `AGENTS.md`** of the documentation
repository:

- in the working folder: `../tajweed-docs/AGENTS.md` (the five repositories sit side by side in the working folder);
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
4. **No secret in the repository** — it is public. Secrets only in environment variables (§ Settings below).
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

Added 2026-11-22 with its first use: **ShedLock 7.11.0** (`shedlock-spring`, `shedlock-provider-jdbc-template`; checked
on Maven Central that day) for the daily health check of the audio sources. The check itself uses the JDK's
`HttpClient` (one `HEAD` per source), and its test a local JDK `HttpServer` — no WireMock needed yet. 2026-11-22: the
first HTTP interface client (`HadeethEncClient`, `@HttpExchange` on `RestClient`); the Quran Foundation's client uses the
JDK `HttpClient` directly (its token and headers change per call). The tests of both use a local JDK `HttpServer` —
still no WireMock and no new library.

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
    reciter/                 riwayah, reciter, recitation, recitation_surah, audio_source, ayah_timing:
                             GET /v1/reciters, /v1/reciters/{id}, /v1/recitations/{id}, …/surahs/{n}/timings
                             · scheduler/: AudioSourceHealthChecker (one HEAD per source), AudioSourceHealthScheduler
                             (daily, ShedLock), AudioHealthProperties (tajweed.audio-health.*)
                             · …/surahs/{n}/waveform — audio_waveform: client/ (SurahAudioReader: HTTP + ffmpeg, LoudnessMeter,
                             WaveformProperties: tajweed.waveform.*), service/impl/WaveformQueue (one file at a time)
    dictionary/              F52: GET /v1/dictionaries, /search?q=, /roots?letter=, /{book}/entries/{number} (JdbcTemplate) ·
                             client/DictionaryFileClient · scheduler/: DictionaryManifest, DictionaryImport (each file's SHA-256,
                             each book's count, then the book's rows in one transaction), DictionaryStartupImport (off by default)
                             · search/DictionaryWords — the one place that tidies a word, for the kept words and for the typed ones
                             · the words' roots: WordRootRetrievalController, scheduler/WordRootImport, search/CorpusWords (its alphabet)
                             (marks, hamza, ة/ه, ى/ي, «ال»); the title's words carry «^» in search_vector
    radio/                   radio_station, radio_stream: GET /v1/radios, /v1/radios/{id} · scheduler/:
                             RadioStreamHealthChecker (a GET, first 4 KB, up to three tries), daily with ShedLock
    meaning/                 F34: GET /v1/surahs/{n}/ayahs/{a}/meanings (JdbcTemplate) · scheduler/: WordMeaningManifest, WordMeaningSync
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
    topic/                   F54: GET /v1/topics, …/{code}, …/{code}/stations/{position}, …/{code}/ayahs · scheduler/TopicImport
                             (the rows from content/reviewed/topics.json) · text/ExplanationWords
    life/                    F20, F21, F22, F51, F55: GET /v1/lives, …/{part}, …/{part}/{code}, …/passages/{surah}/{from}/{to} ·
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
  `BookRetrievalServiceImpl.CHAPTERS`, `TopicRetrievalServiceImpl.summaries`; the three slow lists were slow for this alone.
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
  through others** (what two of them share goes to a module of its own, as `text`); nothing that runs uses a migration.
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

## Settings (environment variables)

| Variable | Meaning | Default |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | the production database | local: from `compose.yaml` |
| `CORS_ORIGINS` | the web application's origins, comma-separated | `http://localhost:4200,http://localhost:4201,http://localhost:24201` (the web on this computer) |
| `RATE_LIMIT_PER_MINUTE` | requests per client per minute on `/v1/**` | `120` |
| `AUDIO_HEALTH_ENABLED`, `AUDIO_HEALTH_CRON`, `AUDIO_HEALTH_TIMEOUT` | the daily `HEAD` check of every audio source (ShedLock: one instance) | `true`, `0 30 3 * * *` (UTC), `20s` |
| `FFMPEG_PATH`, `WAVEFORM_ENABLED`, `WAVEFORM_TIMEOUT`, `WAVEFORM_STALL`, `WAVEFORM_RETRY_AFTER`, `WAVEFORM_RECHECK_AFTER`, `WAVEFORM_QUEUE_CAPACITY`, `WAVEFORM_PARALLEL` | the seek bar's loudness: the ffmpeg program, on or off, the limit for one file, how long its sound may stop arriving, how long a failed one is left alone, when a kept one is compared again, how many may wait, how many are read at the same time. ⚠ After installing ffmpeg, close IntelliJ completely and open it again | `ffmpeg` (on the `PATH`), `true`, `15m`, `60s`, `1h`, `30d`, `50`, `1` |
| `SERVER_FORWARDEDHEADERSSTRATEGY` | `native` behind a reverse proxy (the client's address for the rate limit) | `none` |
| `SWAGGER_UI_ENABLED`, `API_DOCS_ENABLED` | the Swagger page and the OpenAPI document | `true` |
| `HADEETHENC_SYNC_ENABLED`, `HADEETHENC_SYNC_CRON`, `HADEETHENC_SYNC_DELAY`, `HADEETHENC_REFRESH_AFTER`, `HADEETHENC_BASE_URL` | HadeethEnc's sync | `true`, `0 0 2 * * *`, `1s`, `30d`, their API |
| `SUNNAH_API_KEY` | sunnah.com's key — never in a file; without it the sync does nothing. ⚠ A Windows user variable is seen only by programs started after it was set: close IntelliJ completely (File → Exit) and open it again (2026-12-07) | — |
| `SUNNAH_SYNC_ENABLED` | sunnah.com's sync (hourly at :15; it stops at 4,500 requests a UTC day and goes on the next) | `true` |
| `QF_CLIENT_ID`, `QF_CLIENT_SECRET`, `QF_ENV` | the Quran Foundation's keys — never in a file (`docs/setup/quran-foundation-keys.md`) | —, —, `prelive` |
| `QF_SYNC_ENABLED`, `QF_SYNC_CRON`, `QF_REFRESH_AFTER`, `QF_AUTH_URL`, `QF_API_URL` | the tafsir and mushaf syncs; the two addresses only for tests | `true`, `0 30 2 * * *`, `6d`, their environment's |
| `QF_SYNC_ON_START` | run the due Quran Foundation syncs when the application starts (a new database; one instance only) | `false` |
| `OSM_ENABLED`, `OSM_OVERPASS_URL`, `OSM_REFRESH_AFTER`, `OSM_DAILY_CAP`, `OSM_TIMEOUT` | nearby mosques (F46): ask Overpass or serve only kept squares, its address, a square's age before asking again, the day's cap for the whole app, a query's time | `true`, overpass-api.de, `30d`, `2000`, `120s` |
| `QF_LIVE_TAFSIRS` | `liveTest` only: tafsir ids to sync instead of the chosen list (pre-live offers none of ours — use `169`) | — |
| (later) `DORAR_API_KEY` | Dorar — never in a file | — |

## Verified on 2026-11-22 (radio, hadith, tafsir)

- `./gradlew build jacocoTestReport integrationTest`: 97 tests, 0 failures — 133 radio stations, Abdul Basit's Warsh
  channel with «ورش عن نافع» and his reciter id, no programme; recitation 38 with its three Hudhaify folders and 114
  surahs; the HadeethEnc sync against a local server (categories, titles, texts as received, an answer without a grade
  refused, Arabic fallback); the tafsir sync against a local server (HTTP Basic token, `x-auth-token` and `x-client-id`,
  bootstrap over two pages, snapshot, row update, a range 1:2 – 1:4 answering for 1:3, the next run from `sync_token`
  with a deletion); the radio check (audio bytes yes; HTML, empty, `500`, closed port no).
- Data checked: 177 mp3quran channels decided; every kept stream answered `200 audio/mpeg` on 2026-11-22 (two that
  answered `404` after eight tries left out).
- **2026-12-19, the Quran Foundation syncs recover by themselves**: when the API refuses a stored token (`410
  resync_required`, `422` token or cursor / filter mismatch) the page glyphs, tafsirs and translations start again from
  a bootstrap (`QuranFoundationException.asksForBootstrap()`); covered by `TafsirSyncIntegrationTest`; 82 unit and 49
  integration tests passed.
- **2026-12-26, the same when the list of translations changes**: the Quran Foundation now answers a token made for another
  list with a plain `422 unprocessable_entity` naming the `sync_token`; `asksForBootstrap()` takes it as the same request
  (`TranslationSyncIntegrationTest`). Seen on the author's backend: 18 translations, 112,248 rows, `OK`. 138 unit and 66
  integration tests passed.
- **2026-11-26, `./gradlew liveTest` with the author's pre-live keys**: token obtained; Content Sync bootstrap and
  snapshot in the shape the sync reads; **pre-live offers only the tafsirs 159, 169, 170, 381, 804, 926 — none of our
  seven Arabic ones** (they are in the public Quran.com list, so expected in production). The sync now skips a chosen
  tafsir its environment does not offer and records which (`content_sync.message`); the live test checks the mechanism
  on tafsir 169 (`QF_LIVE_TAFSIRS=169`, a throwaway test database only): 293 rows = the 7 + 286 ayahs of surahs 1 – 2,
  1:1 covered. HadeethEnc: 72 languages, 493 categories, hadith 2962 with its grade.
- **2026-11-26, the same with the author's production keys**: the token granted with both scopes; all seven chosen
  tafsirs offered; the first run answered `422` «Duplicate resource group: tafsirs» — the filter must name a group once
  with its ids together (`tafsirs:14,15,…`, now so), and the client's errors now carry the API's own message. Second
  run: **42,623 rows, 7 tafsirs, all 7 covering 1:1**, status OK (fewer than 7 × 6,236: a text may cover several
  ayahs).

## Verified on 2026-11-22 (the bundle)

- `./gradlew quranBundle`: `tajweed-quran.sqlite` 4,415,488 bytes, the same SHA-256 on two runs; 6,236 ayahs and both
  search texts equal to the Tanzil files; `pragma integrity_check` ok; 2:255 on page 42, juz 3.

## Verified on 2026-11-22 (the reciter module)

- `./gradlew build jacocoTestReport integrationTest`: 90 tests, 0 failures — with the reciters: 13 reciters,
  7 non-Hafs recitations listening only, al-Muaiqli's muallim 38 surahs and al-Minshawi's 1967 recording 110,
  every timing of al-Minshawi's Al-Baqarah equal to mp3quran's file (287 rows), al-Husary's Warsh recitation
  «ورش عن نافع» with rawi «ورش» and qari «نافع», the excluded at-Tawbah answering `404 NOT_FOUND_TIMINGS`; the health
  check against a local HTTP server (200 audio works; HTML, 404, no answer do not; three failures → `FAILING`).
- Data checked before the import: all 8,926 audio files answered `200 audio/mpeg`; 1,482 timing files, of which 119
  surahs fail the ayah count (Ali al-Hudhaifi's 112 of 114 — excluded whole — and 7 others), listed with reasons.

## Verified on 2026-11-21

- `./gradlew build jacocoTestReport integrationTest`: 75 tests, 0 failures — with the search: both search texts
  stored verbatim beside the right ayah (6,236 rows each), the ten reference queries (e.g. «الصبر» 4 ayahs from
  2:45, «الله» 1,842, «مُحَمَّدٌ» with tashkeel 2 from 3:144), «2:255» → ayah 262, «البقرة» → surah 2, the word
  positions for highlighting (112:1) and none guessed where the spellings split words differently (2:104).
- `./gradlew build jacocoTestReport integrationTest`: 57 tests, 0 failures — among them every one of the 6,236 stored
  ayahs compared with the Tanzil file, the 15:49 quarter, 112 basmalas (95:1 and 97:1 with their shadda), 15 sajdahs.
- `bootRun` on the development database: migrations 1.1.0 and 1.1.1 applied; `GET /v1/surahs/112/ayahs` equal to the
  file, UTF-8.
- A class without Javadoc fails Checkstyle (tried with a probe class, then removed).
- `./gradlew bootRun`: Docker Compose started PostgreSQL 18, Flyway applied `1.0.0 - baseline`; `GET /v1/app-info`
  answered in Urdu; an unknown path answered `404 NOT_FOUND_PATH` in French; a repeated request with `If-None-Match`
  answered `304`.
- CI on GitHub: run #2 green (1 min 41 s — build, unit and integration tests, OpenAPI contract unchanged). Run #1
  failed with exit code 126: `gradlew` had been committed from Windows without the execute bit — fixed with
  `git update-index --chmod=+x gradlew`.
