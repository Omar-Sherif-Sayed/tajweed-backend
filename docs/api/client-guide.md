# The phase 1 API — a guide for the web, Android and iPhone clients (`P0-14`, 2026-11-22)

The exact contract is [`openapi.yaml`](openapi.yaml), generated from the code — every path, parameter and field. This
guide says **how the clients are to use it**, and the rules that are not visible in a schema. The product's rules are
in the parent `AGENTS.md` (§6 data integrity, §8.1 – §8.3 reader, search and playback); this guide applies them.

## 1. Every call

| | |
| --- | --- |
| Base | `https://api.<domain>/v1/…` (the domain is chosen at release, `RT-01`); locally `http://localhost:8080/v1/…` |
| Method | `GET` only (and `HEAD`, `OPTIONS`). There is no login, no key, no cookie, no user data. |
| Language | `Accept-Language` with one of the 22 codes (`ar`, `en`, `ur`, …; a region is ignored: `zh-CN` → `zh`); anything else answers in Arabic. It changes only `message` and the names that exist in that language — never the Quran text. |
| Envelope | Every answer, success or error: `{ "success": true, "code": "OK", "message": "…", "data": … }`. An error has `success: false`, a `code` from the list below and `data: null`. |
| Caching | Every answer carries an `ETag`; send it back as `If-None-Match` and a `304` (no body) means "unchanged". `Cache-Control` says how long to keep it: content 1 day, the books of duas and adhkar and the hadith collections `no-cache` (kept, but asked about each time: a book can be added without a new version), a recitation with its sources' health 1 hour, app info 1 hour. |
| Limit | 120 requests a minute per client by default. Above it: `429 RATE_LIMITED` with `Retry-After` (seconds) — wait, then retry. |
| Browser | CORS allows the web application's own origin only. |

Error codes (a client shows `message`, or its own text for the code — codes never change name):

| Code | Status | When |
| --- | --- | --- |
| `NOT_FOUND_PATH` | 404 | no such path |
| `NOT_FOUND_AYAH` | 404 | the surah has no ayah with this number |
| `NOT_FOUND_RECITER` · `NOT_FOUND_RECITATION` | 404 | unknown id |
| `NOT_FOUND_TIMINGS` | 404 | the recitation has no ayah timings for this surah |
| `INVALID_REQUEST` | 400 | a missing or invalid parameter (a surah outside 1 – 114, a query too long …) |
| `METHOD_NOT_ALLOWED` | 405 | not `GET` |
| `RATE_LIMITED` | 429 | too many requests — see `Retry-After` |
| `INTERNAL_ERROR` | 500 | our fault; retry later |

## 2. Content version and the phones' offline copy

- `GET /v1/content-version` → `version` (16 hex digits) and every source with its SHA-256. A client keeps the version
  of what it has cached; when the server's version differs, it refreshes its cache.
- **The phones do not download the Quran at first launch**: they ship `tajweed-quran.sqlite` inside the application
  (built by this repository, `./gradlew quranBundle` → `build/bundle/`, with `tajweed-quran.manifest.json`: its
  SHA-256, `schemaVersion`, `contentVersion`). Its tables are the server's (`surah`, `ayah`, `ayah_search_text`,
  `content_source`) with the same column names (`docs/database/README.md`), plus `bundle_info`
  (`schema_version`, `content_version`). The app checks the file's SHA-256 against the manifest in a test, and
  compares each of its `content_source.sha256` with the server's entry of the same `code` to know whether its Quran
  text is current. ⚠ The bundle's `content_version` covers only its own five sources; the server's covers every
  source — compare the per-source checksums, not the two versions.
- ☐ How the bundle reaches the phone repositories (a GitHub release of this repository, or a copy committed there) is
  decided on the Android scaffold day (`P0-09`); until then CI keeps it as the build artifact `quran-bundle`.

## 3. The reader (F2) and the index

`GET /v1/surahs` carries `nameMeaning` (since 2026-11-29): the meaning of the surah's name in the request's language
from the Quran Foundation's chapters, where they have one in that language (12 of ours); `null` otherwise, and for
Arabic and English (Tanzil's `nameAr` and `nameEn` serve them). Shown beside the name, never instead of it.


| Need | Call |
| --- | --- |
| The index of the mushaf (114 surahs: names, Makki / Madani, order of revelation, ayahs, first page) | `GET /v1/surahs` |
| The 30 juz with their first ayah and page | `GET /v1/juzs` |
| A page of the Madinah mushaf (1 – 604) | `GET /v1/pages/{page}` — its ayahs (every page begins with a new ayah, so they all start on it) and its **lines as printed** (1405H) |
| A surah, or one ayah | `GET /v1/surahs/{n}/ayahs` · `GET /v1/surahs/{n}/ayahs/{a}` |

Rules:

- **`text` is shown exactly as received** — never trimmed, re-joined, re-encoded or "cleaned" (§6.1). It is drawn with
  the Quran font the reader chose (the King Fahd page fonts by default, §8.1).
- **The basmala.** When `basmalaWordCount` is 4, the text begins with the basmala: a view that draws the basmala as a
  heading leaves out the first four space-separated words; a view that shows the text as one block shows it whole.
  Al-Fatihah (its basmala is ayah 1) and at-Tawbah (none) have 0.
- `hizb` is derived from `hizbQuarter` (four quarters a hizb). The quarter at 15:49 follows the printed copy (Tanzil
  says 15:50) — already applied.
- Every Quran screen shows **`textSource`** (Tanzil's name and link): Tanzil's licence requires it.
- **The printed page** (since 1.7.0, 2026-11-26): `lines` gives the page's 15 lines (8 on pages 1 and 2), top to
  bottom, each `SURAH_HEADER` (its `surahNumber`; the client adds «ترتيبها» and «آياتها» as the printed copy does),
  `BASMALA` (the client draws the first ayah's own first four words) or `TEXT`: the words from `firstWord` of
  `firstAyahId` to `lastWord` of `lastAyahId`, both included — the ayahs' `text` split at single spaces, counted from 0
  (the basmala's words in front of an ayah 1 are never on a text line). Draw each word exactly as received, the ayah's
  number after its last word, and ۞ before each ayah listed in `rubAyahIds` (the first ayah of a hizb quarter, except
  at an ayah 1 — the printed rule; 15:49 as printed). The line breaks come from the DigitalKhatt old-Madinah layout (MIT, **`layoutSource`**,
  credited with the text's source); only positions are stored, the text is always Tanzil's. Each line is justified to
  the page's width; with a font other than the King Fahd page fonts the letters differ from the print, the words and
  the lines do not.
- **The King Fahd letter shapes** (since 1.8.0, 2026-11-27): `qcf` gives the page in the QCF V1 fonts of the Quran
  Foundation's mushaf 2 (the 1405H print) — `lines` (the text lines only: `line` and `glyphs`, each `glyph`,
  `ayahId`, `end` for an ayah's number), `basmala` (the glyphs of 1:1 without its number), `credit` and `creditUrl`.
  Draw every glyph of a page in that page's font `p{page}`, the basmala in the page-1 font, a surah's name with the
  surah-names font (the text `surah` followed by the number in three digits, e.g. `surah059`); words separated by
  one space. An ayah's number may open the next line, as printed. The fonts are bundled with the client (their
  terms: while our account is active, credited «Quran fonts provided by Quran Foundation» — show `credit` with the
  pages and in Sources — never offered on their own); a client draws a page in glyphs only once its font has
  loaded, and otherwise the Tanzil text as above. What is copied, shared and searched is always `text`. `qcf` is
  `null` until the backend has synced the mushaf.

## 4. Search (F16)

`GET /v1/quran-search?q=…&page=0&size=20[&surah=N]` — one box, three kinds of result in one answer:

| Field | Meaning | What the client does |
| --- | --- | --- |
| `ayah` | the ayah a reference names (`2:255`, `٢:٢٥٥`, «البقرة 255», `255` with `surah=2`) | offer "open 2:255" first |
| `surahs` | the surahs a name names (Arabic with or without «سورة» / «ال», Latin spellings, a number) | list them |
| `hits`, `total`, `countsBySurah` | the ayahs that contain the words, by page, in mushaf order, counted by surah | list, grouped by surah |
| `withTashkeel` | whether the query had marks (then the marks had to agree) | show it as a hint |

- Highlighting is a display layer (§6.3): `matchedWords` are indexes of the space-separated words of `ayah.text`,
  from 0; **an empty list means highlight the whole ayah** (the two spellings split words differently in 363 ayahs).
- The phones search offline in the bundle's `ayah_search_text` with the **same tidying rules** (`AGENTS.md` §8.1
  rule 3), and must pass the same ten reference queries: `src/test/resources/search/reference-queries.csv`.

## 4.1 The Arabic dictionary (F52)

| Need | Call |
| --- | --- |
| The books | `GET /v1/dictionaries` — an empty list means the books are not loaded on this server: say so |
| The one search box | `GET /v1/dictionaries/search?q=&dictionaries=lisan,nihaya&page=&size=` — `counts` by book, `results` in order: `ROOT`, `HEAD`, `TEXT` (the words together), `WORDS` (apart) |
| Browsing | `GET /v1/dictionaries/roots?letter=ك` — the roots, each with the first entry to open |
| An entry | `GET /v1/dictionaries/{book}/entries/{number}?q=` — the whole text, `sameRoot`, `previous`, `next` |

- `marks` are character positions in `snippet` or `text`: a display layer, the text itself is never changed (§6.3).
- When `rootInferred` is true the screen says the root is not written in the book. An ayah inside an entry is shown as the book has it, never as the mushaf.
- The books are Arabic in every interface language (`lang="ar"`, right to left).
- «[غير ظاهر لتعارضه مع سياسات الموقع]» inside a `text` is not the book's: it stands for a passage that is not shown. Write it in the visitor's language, apart from the book's words. A number that is missing between two entries was left out the same way.

### The encyclopedia of terms

| Need | Call |
| --- | --- |
| The terms of a letter, those that answer a search, or the ones in most books | `GET /v1/terms?letter=ش` · `?q=` · neither; with `page` and `size` — `letters` with their counts, `dictionaries` the books |
| One term | `GET /v1/terms/{slug}` — `books` by the year their authors died, each with its entries whole; `previous`, `next` |

- Two words that differ in their vowels alone are one page: show each entry under its own `head`.

## 4.2 The words of an ayah (F34, F52)

| Need | Call |
| --- | --- |
| The way into the dictionary | `GET /v1/surahs/{surah}/ayahs/{ayah}/roots` — the words that have a root, each with the entry to open |
| The meanings of its difficult words | `GET /v1/surahs/{surah}/ayahs/{ayah}/meanings` — `books` in order, each with its `credit` and `version`; no book when none explains a word of the ayah |

- Show `phrase`, a colon, and `meaning` as they are, in Arabic; name the book, its source with the link, and the version when there is one.
- `entry` opens the entry of the dictionary (`/v1/dictionaries/{code}/entries/{entry}`); it is empty for a book that is not in the dictionary.

## 5. Recitation (F3, F4) and resilient playback (F11)

| Need | Call |
| --- | --- |
| The reciter picker | `GET /v1/reciters` — each reciter with his recitations, Hafs first |
| The reciters by name alone, for a search | `GET /v1/reciters/names` |
| What a player needs | `GET /v1/recitations/{id}` — `surahs`, `sources` in order, `credits` |
| Following the ayahs in a surah file | `GET /v1/recitations/{id}/surahs/{n}/timings` |
| The wave of the seek bar | `GET /v1/recitations/{id}/surahs/{n}/waveform` |

Rules:

1. **Say the riwayah plainly** (the author, 2026-11-22): every recitation shows `riwayah.nameAr` (or `nameEn`); when
   `listeningOnly` is true (not Hafs), the screen says «للاستماع فقط — النص المعروض برواية حفص عن عاصم» and the
   player **does not follow or highlight the Hafs text** (§6.7).
2. **Only what exists**: offer a surah only if it is in `surahs` (al-Muaiqli's muallim has 38). A `style` may be
   absent — then show the recitation's own label (`nameAr`).
3. **A file's address**: `urlTemplate` with `{surah}` and `{ayah}` written as three digits (`2:255` → `002`, `255`).
   `SURAH_FILE` sources have `{surah}` only; `AYAH_FILE` sources have both.
4. **Per-ayah playback and highlighting**:
   - with an `AYAH_FILE` source: play the ayah files in order;
   - with a `SURAH_FILE` source: play the surah file and use the timings (milliseconds; ayah 0, when present, is what
     comes before ayah 1); seek to `startMs` to start at an ayah;
   - with neither (`hasTimings` false and no ayah files): whole surahs only — the range modes are not offered.
5. **Resilient playback (§8.3)**: try the sources in `priority` order. On an error, retry the same source with a
   growing delay (capped at 30 s), then the next, round and round, **without limit**, until the user stops; when the
   device's network comes back, retry at once; a file resumes where it stopped; the screen shows «جارٍ إعادة الاتصال…».
   **A failure is not only an error** (2027-01-01): a live stream that falls silent or «ends», a surah file that ends before its last ayah, and about
   10 s without sound or data are failures too — a player often says nothing when the network goes. What the user or the device paused is never started again.
   `status: FAILING` only means the daily check failed three times — try it after the others, never drop it.
   A fallback source of the same recitation is the same recording (measured), so the position carries over; but a
   fallback `AYAH_FILE` source resumes at the ayah, not at the millisecond.
6. **Downloads (F28)**: allowed only where `downloadAllowed` is true — today **no source** (waiting for the owners'
   written permission). Otherwise streaming only, and the screen says so.
7. **Credits**: show `credits` (mp3quran, and EveryAyah when one of its folders is a source) on the player.
8. **The seek bar** (`SURAH_FILE` only): `data.status` is `READY` (`peaks`: base64, one unsigned byte per `stepMs`), `COMPUTING` (`202`: ask again after
   2 s, 3 s, 5 s … up to 30 s) or `UNAVAILABLE`. Until `READY` draw a plain bar, **never a wave that is not the recording's own**. One segment per ayah from
   the timings; the bar runs in the page's direction.

## 6. Radio (F7)

| Need | Call |
| --- | --- |
| The stations | `GET /v1/radios` — `stations` in order, `credits` (mp3quran) |
| One station | `GET /v1/radios/{id}` |

- Recitation only (the author, 2026-11-22): a station is one reciter (`RECITER`, with `reciterId` when he is in
  `/v1/reciters`) or several (`RECITERS`). `riwayah` is given only when the channel names it; otherwise it is absent and
  the screen does not guess one.
- Play `streams` in `priority` order with the rules of §5 rule 5 (retry, next stream, without limit); a radio resumes at
  the live point. `status: FAILING` = three failed daily checks — try it last, never drop it.
- The stream is played directly from its address; never relayed through our server (`AGENTS.md` §8.4).

## 7. Hadith — HadeethEnc (F13, F29, F35)

| Need | Call |
| --- | --- |
| The categories (a tree: `parentId`) | `GET /v1/hadith-categories` |
| The hadiths of a category and its sub-categories | `GET /v1/hadith-categories/{id}/hadiths?page=0&size=20` |
| One hadith | `GET /v1/hadiths/{id}` |

- A hadith is always given in Arabic (`arabic`); `translation` is the request's language when HadeethEnc publishes it,
  otherwise absent — then the screen shows the Arabic with a note (`AGENTS.md` §6.10). Titles say their language
  (`titleLanguage`).
- **Show everything as received**: the text, `attribution`, `grade` (never apart from the hadith), `explanation`,
  `hints`, `wordsMeanings`, `reference`. Nothing is shortened or reworded — their condition and ours.
- **Credit on every hadith screen**: `credit.name` and a link to `sourceUrl` (the hadith's page on HadeethEnc) — their
  condition of 2026-11-22.
- A list item carries `grade` — the grade in Arabic as HadeethEnc states it (since 2026-11-29), so a list such as the
  virtues (F29) shows it and keeps only sahih and hasan.
- The phones keep what they have read for offline use (their permission covers it); the content is never written into
  a file of a repository.

### 7.1 The collections — sunnah.com (F13, since 2026-12-07)

| Need | Call |
| --- | --- |
| The collections that have hadiths (al-Bukhari, Muslim, …) | `GET /v1/hadith-collections` |
| The books of a collection | `GET /v1/hadith-collections/{name}/books` |
| The hadiths of a book, in order | `GET /v1/hadith-collections/{name}/books/{book}/hadiths?page=0&size=20` (size 1 – 100) |

- A hadith carries `texts`: one per language as received (Arabic first, then English, then the others), each with its
  chapter, `body` (HTML as received — shown as HTML, never edited) and `grades` (each with `gradedBy` — every one shown,
  none chosen by us, F13).
- **Credit on every screen**: `credit.name` and a link to `sourceUrl` (the hadith's page, `sunnah.com/urn/{urn}`).
- A hadith number is unique only inside its book (some collections number every book from 1).
- Unknown collection or book: `404` with `NOT_FOUND_HADITH_COLLECTION` / `NOT_FOUND_HADITH_BOOK`. Until the first sync
  the list is empty.

## 8. Tafsir (F5, F26)

| Need | Call |
| --- | --- |
| The tafsirs, in order | `GET /v1/tafsirs` |
| Every tafsir of an ayah ("read all its tafsirs" — F26) | `GET /v1/surahs/{n}/ayahs/{a}/tafsirs` |
| One tafsir of an ayah | `GET /v1/tafsirs/{id}/surahs/{n}/ayahs/{a}` |

- A text may cover several ayahs: `from` … `to` (`surah:ayah`). Show it once for the whole range, with the range.
- `text` is HTML as the Quran Foundation sends it: render the markup, never edit the words.
- Show `credit.name` («Quran data provided by Quran Foundation») and each tafsir's name — their terms.
- The list is empty until the backend has synced (it needs the Quran Foundation's credentials); with the pre-live
  credentials only surahs 1 – 2 have texts.

## 9. About (F15) and Sources (F17)

- `GET /v1/app-info` — the name in the request's language (Arabic or English), the author and his one link, the API
  version, the 22 languages.
- `GET /v1/content-version` — every content source with its licence, link, SHA-256 and date: the content part of the
  Sources section. The fonts, the software libraries and the map are credited by each client from its own list.
- The privacy statement waits for the public e-mail and postal address (`RT-04`).

## 10. Nearby mosques (F46, since 2026-11-29)

| Need | Call |
| --- | --- |
| The mosques of a half-degree square | `GET /v1/mosques?cell=60:62` |

- **The place never leaves the device.** The client works out the squares around the visitor — `floor(lat × 2):floor(lon × 2)`,
  and the neighbours on the nearer sides (2 × 2, ≈ 110 km together) — asks for each, and measures the distances and
  directions itself.
- The first request for a square waits for OpenStreetMap (a minute or more in a city); after that it is instant for
  30 days. Ask the visitor's own square first and show it, then the others. `503 UNAVAILABLE_MOSQUES` when a square
  was never kept and OpenStreetMap cannot be asked now; `400 INVALID_MOSQUE_CELL` for a malformed square.
- **Credit on the screen**: `credit.name` («© OpenStreetMap contributors») linked to `credit.url`, and the ODbL. No map
  tiles come from OpenStreetMap's servers.

## 11. Translations of the meanings (§8.9, since 2026-12-01)

| Need | Call |
| --- | --- |
| A surah's translations in the interface language | `GET /v1/surahs/{n}/translations` (the language from `Accept-Language`) |

- `translations` holds one item per source — QuranEnc (`provider: QURANENC`) and the Quran Foundation
  (`QURAN_FOUNDATION`). **Show them as tabs side by side**, neither presented as first (the author, 2026-12-18), and
  remember the visitor's tab on the device.
- Each `source` names it: `providerName` («QuranEnc.com» / «Quran Foundation») and `providerUrl`, `name`,
  `translator`, `version` and `updatedAt` (QuranEnc; `null` when not listed), `quranEncUrl`. **Credit under every
  translation** — for QuranEnc in their words: «المصدر: QuranEnc.com» with the name and the version.
- No items: the language has none (Arabic; Malay for now) — show the Arabic with a note (`AGENTS.md` §6.10).
- `text` is as received; empty when the source has no translation for that ayah (Korean 20:5) — say so, never fill it
  from the other source. The Quran Foundation's footnote marks (`<sup foot_note=…>…</sup>`) are taken out for reading;
  QuranEnc's `[4]` marks stay, and `footnotes` holds its notes — **folded behind a button** (the author, 2026-12-18).
  Never change a word. A translation is never shown as the Quran: the Quran is the Arabic text.

## 12. The adhkar — «حصن المسلم» (F12, F29, since 2026-12-08)

| Need | Call |
| --- | --- |
| The book's parts in order (−1 the preface, 0 «فضل الذكر», 1 – 132 its chapters) with their number of adhkar | `GET /v1/adhkar/chapters` |
| One part: its own text, its adhkar, the previous and next part | `GET /v1/adhkar/chapters/{number}` |
| The virtues the book states (F29), in order | `GET /v1/adhkar/virtues` |

- A text (`intro`, a dhikr's `body`, a virtue's `body`) is `text` + `footnotes` + `quran`. In `text`, a footnote mark is
  written `⟦page:marker⟧` — show it as the number of that footnote in `footnotes` (its order there is the order of the
  marks); the n-th `﴿…﴾` is the passage of `quran` whose `occurrence` is n. **Never show the letters between ﴿ ﴾**:
  show the passage's `ayahs` (Tanzil's text, cut at the quoted words; `toEnd` says the ayah's end — and its number —
  is included) inside ﴿ ﴾ in the Quran font.
- A dhikr: `number` (the book's), `numberInChapter`, `page` (in the author's PDF, `source.bookUrl`), `repeatCount` and
  `repeatText` (the book's own words for it — both `null` when it has no single count: count once), and `sunnah`
  (`url` — its page on sunnah.com — and `english`, sunnah.com's English when synced, else `null`).
- **Both sources on every screen** (the author, 2026-12-07): `source.title`, `source.author`, a link to `source.bookUrl`
  (the Sheikh's site) and to `source.sunnahComUrl`, and `source.notice`.
- Unknown part: `404` with `NOT_FOUND_ADHKAR_CHAPTER`.

## 13. The duas, the ruqyah and the Names of Allah (F23, F38, F39, since 2026-12-26)

| Need | Call |
| --- | --- |
| The three books, each with its chapters, and the 99 Names | `GET /v1/books` |
| The books of one section only: what its page needs, without the index of the other books (since 2027-01-01) | `GET /v1/books?kind=DUA` |
| One chapter: its own text, its items, the previous and next chapter | `GET /v1/books/{code}/chapters/{number}` |
| A search in the texts of the books of one kind, in one of them or in all (since 1.20.0) | `GET /v1/books/search?kind=RUQYAH&q=…&book=…&page=0&size=20` |

- `code` is `DUA_KITAB_SUNNAH` («الأدعية»), `RUQYAH_KITAB_SUNNAH` («الرقية الشرعية») or `ASMA_SHARH` («أسماء الله الحسنى»); choose a
  book by its code, never by its place in the list. A text is `text` + `footnotes` + `quran`,
  drawn exactly as in §12; never show the letters between ﴿ ﴾.
- An item: `number` (the book's, `null` for a paragraph), `heading` (a heading of the book inside the chapter), `page`,
  `repeatCount` and `repeatText`. A dua of the Quran is one with a passage; chapter 6 of the duas holds them all.
- `names` (only in `ASMA_SHARH`): `number` (1 – 99, the book's), `name`, `chapter` — the chapter that explains it; one chapter can
  explain several Names. The other chapters are the rest of the book: its introduction, its studies and the fatwas.
- `intro` that is only a mark is the footnote of the chapter's title.
- **On every screen**: `source.title`, `author`, `edition`, a link to `source.sourceUrl`, `source.notice`, and the link that reports
  a mistake.
- `GET /v1/books/search` without `kind` searches every book, «حصن المسلم» among them (2026-12-29, for the library F14).
- `source.kind` is the section: `DUA`, `RUQYAH`, `NAMES`, `ADHKAR`, `VIRTUES` or `KNOWLEDGE` (since 1.22.0: the scholars' books, F14). Books beside al-Qahtani's come from private files and may be missing:
  `ASMA_ZAJJAJ`, `ASMA_KHATTABI`, `ADHKAR_NAWAWI`, `TIBB_NABAWI` («الطب النبوي»), `FADAIL_QURAN` («فضائل القرآن»), `KALIM_TAYYIB` («الكلم الطيب»), `DAWAT_KABIR` («الدعوات الكبير»), `FADAIL_NASAI` (al-Nasa'i's «فضائل القرآن»: the same title as Ibn Kathir's, so show the author), `YAWM_NASAI` (al-Nasa'i's «عمل اليوم والليلة»: 43 of its chapters have the one title «نوع آخر», so show them in the book's order), `YAWM_SUNNI` (Ibn al-Sunni's «عمل اليوم والليلة»: the same title again, and so many chapters titled «نوع آخر»), `WABIL_SAYYIB` (Ibn al-Qayyim’s «الوابل الصيب», including the opening treatise). Its paragraphs have null numbers and pages. The page belongs to the chapter. `DUA_TABARANI` (al-Tabarani's «الدعاء», kind `DUA`: 32 of its chapters are titled «باب منه», so show the page and the `part`), `TIBYAN_NAWAWI` (al-Nawawi's «التبيان في آداب حملة القرآن», kind `VIRTUES`: a book of prose without numbers; a «فصل» the author left without a title has its opening words as `title`, and its text begins whole with «فصل: »). Offer only those in the list; `chapters[].part`
  is the part of the book a chapter stands in.
- The search answers whole texts (`body`), those that hold the words together first; `counts` says how many each book of the kind holds, whatever
  book was chosen. «حصن المسلم» (`HISN_ALMUSLIM`) is among the kind `ADHKAR`.
- Unknown book or chapter: `404` with `NOT_FOUND_BOOK_CHAPTER`.

## 14. What is not here yet

Prayer times and the Qibla are calculated on the device (no API); the default method of each country is in the
documentation repository (`docs/data-sources/prayer-methods.md`, `P2-D1`). Dorar's encyclopedias come with their phase.
A client never calls mp3quran's, EveryAyah's, HadeethEnc's or the Quran
Foundation's or sunnah.com's APIs itself — only the audio files and streams, through their addresses.

## 15. The topics — «أبواب العلم» (F54, since 1.21.0, 2026-12-29)

| Need | Call |
| --- | --- |
| The subjects by group | `GET /v1/topics` |
| The subjects by name alone, for a search | `GET /v1/topics/names` |
| A subject: its stations, books, linked subjects, and the surahs whose explanation names it | `GET /v1/topics/{code}` |
| A station: its ayahs, its chapters of hadith whole, then the scholars' chapters by title | `GET /v1/topics/{code}/stations/{position}` |
| The ayahs whose explanation names the subject, all or of one surah | `GET /v1/topics/{code}/ayahs?surah=&page=0&size=20` |

- **The ayahs come first on the screen**, then the hadiths. `quoted` and `explained` are two lists and are never joined: the first are
  the ayahs the scholars quote in these chapters, the second those whose text in `tafsirName` names the station. The second is not a
  complete index of the Quran: name the book above it.
- A hadith its source grades weak is shown apart, with its grade. A chapter's `title` and `intro` are the source's HTML.
- `scholars` (since 1.22.0): chapters of the books of `KNOWLEDGE`, already by the years their authors died in; one opens with
  `GET /v1/books/{book}/chapters/{number}`.
- `stations[].title` is Arabic, from the scholars' chapter titles; the names of the subjects in the 22 languages are texts of the client.
- Unknown subject or station: `404` with `NOT_FOUND_TOPIC`.

## 16. The Lives — «السير» (F20, F21, F22, F51, F55, since 1.23.0, 2026-12-30)

| Need | Call |
| --- | --- |
| Every life by its name and counts, in the four parts | `GET /v1/lives` |
| The lives by name alone, for a search | `GET /v1/lives/names` |
| A part with what its page shows | `GET /v1/lives/{part}` — `prophets`, `seerah`, `companions`, `scholars` |
| A life, whole | `GET /v1/lives/{part}/{code}` |
| Who learnt from whom, the men and the links with the book's sentence | `GET /v1/lives/teachers`; of one life: `GET /v1/lives/{part}/{code}/teachers` |
| A place of the Quran with its explanation | `GET /v1/lives/passages/{surah}/{from}/{to}` |

- The Rightly Guided Caliphs are the group `caliphs` of `companions`; `hadiths` of that part gives the hadith each group opens with.
- **Two lists of ayahs, never joined**: `named` are the ayahs in which the prophet's name itself stands (`surahs[].ayahs` counts the times
  the name stands), `quoted` the places the first scholar quotes in these chapters, without their text: ask for the one the visitor opens.
- `hadithChapters` are whole, like a station's (§15), the two Sahihs first; a hadith its source grades weak is shown apart with its grade.
- `chapters[]` give a chapter's first words and its number of words; it opens with `GET /v1/books/{book}/chapters/{number}`.
- `dates[]` are the words of each book, side by side; where two books differ both are shown, and none is preferred.
- `links[]` are the kinships an ayah states, with that ayah. A scholar's `books[]` say where each is read: a collection of hadith, a
  book of the scholars or a tafsir. `diedAh` is null when no source here records the year.
- The names are Arabic. No picture of any prophet or Companion, and the honorifics are never left out.
- Unknown part or life: `404` with `NOT_FOUND_LIFE`; an unknown place: `404` with `NOT_FOUND_AYAH`.
