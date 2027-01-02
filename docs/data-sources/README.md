# Content source files of this repository

Every file the backend imports content from, with its origin, licence and SHA-256. The files live in
`src/main/resources/content/` (so they ship inside the application and the import can read them), are **never edited**
(`AGENTS.md` §6.1 of the documentation repository), and `.gitattributes` marks them `-text` so Git never changes a
byte. The Quran imports (`db.migration.V1_0_1__ImportQuranText`, `V1_0_2__ImportQuranSearchText`,
`V1_0_3__ImportMushafLines`) refuse any file whose checksum differs from the constant they hold; the catalogues
(`R__01_Reciters`, `R__02_Radios` — repeatable, since the squash of 2026-12-01) refuse any file that differs from
`content/reviewed/catalogue.sha256`. The same checksums are recorded in the `content_source` table and served by
`GET /v1/content-version`. Some sources are **not files at all** — they are fetched at run time (below).

The product-wide register of every source (including those used only by the clients) is in the documentation
repository: `docs/data-sources/` and `docs/permissions/README.md`.

| File | Bytes | SHA-256 | Origin | Licence | Checks |
| --- | ---: | --- | --- | --- | --- |
| `content/tanzil/quran-uthmani.txt` | 1,396,087 | `6933e133dd56db778c801bf738848454e43648105a151e8d84d86a7cae39ec5f` | Tanzil Quran Text (Uthmani, Version 1.1), downloaded 2026-11-17 with the author's permission from `https://tanzil.net/pub/download/index.php?marks=true&sajdah=true&tatweel=true&quranType=uthmani&outType=txt-2&agree=true` (options: pause marks, sajdah signs, tatweel below superscript alefs on; rub-el-hizb signs off) | CC BY 3.0 — verbatim copies only; the source shown with a link to tanzil.net; the notice kept in the file (it is, at the end) | 6,236 lines, 114 surahs; the DigitalKhatt old-Madinah layout has the same words in every ayah (2026-11-17); a test compares every stored ayah with this file |
| `content/tanzil/quran-data.xml` | 77,234 | `8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a` | Tanzil Quran Metadata 1.0 — `https://tanzil.net/res/text/metadata/quran-data.xml`, downloaded 2026-11-17 | CC BY 3.0 (Tanzil terms) | 114 surahs, 604 pages (equal to the layout's page starts), 30 juz, 240 quarters, 15 sajdah places |
| `content/reviewed/hizb-quarter-corrections.csv` | 1058 | `842987b2eba1ae152f176512599cc89796ef04a191e8f3b3ad4750baa5c2c138` | Written in this project on 2026-11-21 from the checks of 2026-11-17: one row — quarter 106 starts at 15:49 (Tanzil: 15:50), with its evidence | MIT (this repository) | the import refuses a row whose Tanzil start does not match the metadata |
| `content/digitalkhatt/quran_text_old_madinah.ts` | 1,556,898 | `08972d48c6c250fda4ce9c58a2f23be52c17b0cf097ac093a040e3c392b79f07` | DigitalKhatt — the old Madinah mushaf (1405H) laid out as 604 pages of lines; `github.com/DigitalKhatt/digitalkhatt.org`, commit `4213fab9892774f74f7164c70a70dd84a14f0215`, `ClientApp/src/app/services/`, downloaded 2026-11-17 (copied unchanged from `tajweed-docs/docs/design/prototypes/assets/`, 2026-11-26). **Only its line breaks are used** — its own text is never shown | MIT (`content/digitalkhatt/LICENSE-digitalkhatt.org-MIT.txt`) | read as text, never executed; `V1_7_1` matches each of its words to the next Tanzil word by letters only (77,433 of 77,433), checks every Tanzil token on exactly one line, 604 pages × 15 lines (8 on pages 1 – 2), 114 headers, 112 basmalas, every ayah on its Tanzil page, every page beginning with a new ayah; the author's printed copy matched it on pages 1, 2, 5, 263, 264, 545, 546 (2026-11-17) |
| `content/tanzil/quran-simple.txt` | 1,353,702 | `b3638f5cf03e2b05e4000efc0e4b656aafb3cf6ed28f8770b6497c5b43c46089` | Tanzil Quran Text (Simple, Version 1.1) — the **search text with tashkeel**, never displayed — downloaded 2026-11-21 with the author's permission («Yes, download both») from `https://tanzil.net/pub/download/index.php?marks=false&sajdah=false&rub=false&tatweel=false&quranType=simple&outType=txt-2&agree=true`. ⚠ Although the options asked for no marks, Tanzil's file still holds the pause marks, ۞ and ۩; the search's tidying function ignores them (U+06D6 – U+06ED), and the file is kept as received | CC BY 3.0 — verbatim copies only | 6,236 lines in the same surah / ayah order as the Uthmani text (checked by the import); a test compares every stored row with this file |
| `content/tanzil/quran-simple-clean.txt` | 794,910 | `1862ee63c70fbfc6285e0bb0b9587b89beb5b7891109a4d543d9d2cf8283e8c8` | Tanzil Quran Text (Simple Clean, Version 1.1) — the **search text without tashkeel**, never displayed — same day, same address with `quranType=simple-clean` | CC BY 3.0 — verbatim copies only | as above; in 363 ayahs the words are split differently from the Uthmani spelling (e.g. «يَـٰٓأَيُّهَا» / «يا أيها») — there the search highlights the whole ayah |

### The catalogues since the squash of 2026-12-01 — `R__01_Reciters`, `R__02_Radios`

The reciter and radio catalogues are **repeatable migrations** (the author's decision, 2026-12-01 —
`tajweed-docs/docs/plan/review-2026-12-01.md` §3): one reviewed file per kind, every file's SHA-256 in
`content/reviewed/catalogue.sha256`, and Flyway runs both again whenever that manifest changes. They write only the
difference with the database; the ids of recitations, reciters and stations are in the files and never change.

| File | SHA-256 | What |
| --- | --- | --- |
| `content/reviewed/catalogue.sha256` | — (its CRC-32 is the migrations' checksum) | the SHA-256 of every file below; written by `./gradlew catalogueSums` |
| `content/reviewed/catalogue-sources.csv` | `633b161af850546796da6e098ee78b90f8358906f5b6daa48d5a3adeac4901ca` | the rows of `content_source` for the catalogue files (code, path, date, licence, link, name) |
| `content/reviewed/recitations.csv` | `62da10178915d016a5b1acf8c06adb8bf585a6113898c6568ad64ad02a8ee4b9` | the 95 recitations of 48 reciters — the files of 2026-11-22 and 2026-12-01 merged; columns as before plus `reciter_id` |
| `content/reviewed/audio-check.csv` | `e8be1a9c5bd4c7f0edf4745823dc71aff6a4e8ac0ab181d64b9b4d3c52e1a3d3` | the four audio checks merged — 19,674 files |
| `content/reviewed/timing-exclusions.csv` | `3149e278e34728278f9c089a2b2b262e45cf8979ac1834a04ade511961e04305` | the two lists merged — 12 rows |
| `content/mp3quran/timings/SHA256SUMS` and `timings/<moshaf>.zip` | `a2991da124ba8e3d678f6965751419c1009b0e55df470c21cf54295d0453e259` (manifest) | the 4,218 timing files of 37 moshafs, byte for byte, one zip per moshaf (10.9 MB instead of 66 MB); the manifest holds each file's own SHA-256 |
| `content/reviewed/radios.csv` | `fb3bea720082c4dcf8fa62e9646de8b02a8a20437008e7d5f16b3b0a2c084c76` | the decisions of 2026-11-22 with a new first column, `station_id` — the ids already in use |
| mp3quran's lists, EveryAyah's list, `radio-check.csv` | unchanged — see the tables below | |

**Adding a reciter:** fetch and check its files as before (the scripts of the session records), add its rows to
`recitations.csv` and `audio-check.csv` (and its timing zip, manifest lines, exclusions), run
`./gradlew catalogueSums`, run the tests. No migration is written.

The sections below are the history of the files as they were first imported.

### The reciter catalogue (1.3.1, 2026-11-22 — history: merged on 2026-12-01, see above)

| File | Bytes | SHA-256 | Origin | Licence | Checks |
| --- | ---: | --- | --- | --- | --- |
| `content/mp3quran/reciters-ar.json` | 167,625 | `e883052abb0868fcfdf14a89bb3bcc25a419a1b70fe27e862af3e00d8e5a3a08` | `https://www.mp3quran.net/api/v3/reciters?language=ar`, 2026-11-22 — 244 reciters with their moshafs (id, label, `rewaya_id`, `server`, `surah_list`) | mp3quran.net: «جميع الحقوق متاحة للجميع و يحق لأي زائر أو مطور استخدام اي مادة أو رابط من الموقع» (mp3quran.net/ar/privacy, read 2026-11-20); downloaded with the author's permission (2026-11-22) | the import finds every chosen reciter and moshaf in it, and checks each moshaf's riwayah, style and surah count |
| `content/mp3quran/reciters-en.json` | 165,381 | `1746ff7c10401ba3bce0328e9334696b0b682f45ca996d346af4760505ca5836` | `…/reciters?language=eng`, 2026-11-22 — the English names and labels | mp3quran.net: «جميع الحقوق متاحة للجميع و يحق لأي زائر أو مطور استخدام اي مادة أو رابط من الموقع» (mp3quran.net/ar/privacy, read 2026-11-20); downloaded with the author's permission (2026-11-22) | the same moshafs as the Arabic file |
| `content/mp3quran/riwayat-ar.json` | 2,365 | `729481970579c75439dba2dcef2868f3e2edc285e4288f7b0e9b1226091b01b4` | `…/riwayat?language=ar`, 2026-11-22 — the riwayah names («ورش عن نافع») | mp3quran.net: «جميع الحقوق متاحة للجميع و يحق لأي زائر أو مطور استخدام اي مادة أو رابط من الموقع» (mp3quran.net/ar/privacy, read 2026-11-20); downloaded with the author's permission (2026-11-22) | every chosen riwayah is named «rawi عن qari»; id 1 is «حفص عن عاصم» |
| `content/mp3quran/riwayat-en.json` | 991 | `7632fbd6588b1a81669fd2019a5fe020855c249bcf0fcc03a90ff145bd276277` | `…/riwayat?language=eng`, 2026-11-22 | mp3quran.net: «جميع الحقوق متاحة للجميع و يحق لأي زائر أو مطور استخدام اي مادة أو رابط من الموقع» (mp3quran.net/ar/privacy, read 2026-11-20); downloaded with the author's permission (2026-11-22) | — |
| `content/mp3quran/ayat-timing-reads.json` | 38,306 | `b22204b9af280a4bcfbbf9bfd44129a6744d6b3d97b14fed3306207df8ac7e78` | `…/ayat_timing/reads`, 2026-11-22 — the 115 moshafs with timings | mp3quran.net: «جميع الحقوق متاحة للجميع و يحق لأي زائر أو مطور استخدام اي مادة أو رابط من الموقع» (mp3quran.net/ar/privacy, read 2026-11-20); downloaded with the author's permission (2026-11-22) | timings are imported only for a chosen Hafs moshaf listed here |
| `content/mp3quran/timings/&lt;moshaf&gt;/&lt;surah&gt;.json (1,482 files, 19.9 MB) and `timings/SHA256SUMS`` | 116,166 (manifest) | `65aacbecbb174180b8cf68b46b116c313e4a680833e7db857caa989ddd96d2a2 (manifest)` | `…/ayat_timing?surah=&read=` for the 13 timed Hafs moshafs (112, 118, 119, 53, 51, 106, 133, 92, 54, 31, 81, 30, 74), 2026-11-22; the manifest (ours) holds the SHA-256 of every file | mp3quran.net: «جميع الحقوق متاحة للجميع و يحق لأي زائر أو مطور استخدام اي مادة أو رابط من الموقع» (mp3quran.net/ar/privacy, read 2026-11-20); downloaded with the author's permission (2026-11-22) | every surah: ayahs 1 to the Tanzil count (ayah 0 allowed first), times going forward; failures only through `reviewed/timing-exclusions.csv` — 74,977 rows imported |
| `content/everyayah/recitations.js` | 10,907 | `cde8cc62f7a6d830bd61934d279d8c4ab890d9db440087d1db51a9bd55864ee6` | `https://everyayah.com/data/recitations.js`, 2026-11-22 — EveryAyah's folders with name and bitrate | ⏸ no published terms; request #20971 sent 2026-11-20. The author (2026-11-22): **streaming only** until they answer, credited, downloads off | every chosen folder is in it with its bitrate («64kbps» or «64Kbps») |
| `content/reviewed/recitations.csv` | 5,839 | `76ae598ed5b7176bb556d4f02dc3444c13a71d01a7c2e42f21e9aefb833341e1` | ours, 2026-11-22: the 37 recitations chosen with the author, in order, each with its evidence | MIT (this repository) | the import checks every row against the sources |
| `content/reviewed/timing-exclusions.csv` | 860 | `4a02a15afd7079d320d70d20b6e8c0bf0949f369abaedcc86695616495b1b78b` | ours, 2026-11-22: the mp3quran timings that fail the checks, with the reason — Ali al-Hudhaifi's whole set (112 of 114 surahs miss their last ayah: the numbering cannot be trusted), and 7 single surahs (al-Minshawi, Abdul Basit mujawwad and al-Shuraim at-Tawbah 129 missing; al-Husary Al-Fatihah 7 missing; al-Shuraim Yusuf 5 extra, at-Talaq 1 missing, ash-Shams 1 extra) | MIT (this repository) | the import refuses an unlisted failure, a listed surah that passes, and a whole set that does not fail in most surahs |
| `content/reviewed/audio-check.csv` | 481,761 | `129511595f14866aee2cfd29dfa6124485ec8c87028e6ba9f4352ab94a8cbef0` | ours, 2026-11-22: one `HEAD` of every audio file of the selection — 2,998 mp3quran surah files and the first and last ayah of every surah of 25 EveryAyah folders (5,928) — status, size and content type | MIT (this repository) | all 8,926 answered `200` with an audio content type; a surah is listed for a recitation only when its file did |

**Is an EveryAyah folder the same recording as an mp3quran recitation?** Measured, not assumed: for the last ayah of
every surah, the EveryAyah file's length (bytes × 8 ÷ its stated bitrate) is compared with mp3quran's timing of that
ayah. Same recording when at least 90 % of the ayahs agree within 5 %; the controls (one reciter's files against
another reciter's timings) give 15 – 23 %. Proven the same, and attached as a fallback after the mp3quran file:
al-Minshawi murattal (99 %), al-Husary murattal (100 / 98 %), Abdul Basit murattal (100 %), al-Tablawi murattal
(100 %), al-Shuraim (95 / 94 %). Not the same recording, or not measurable (no timings), so kept as their own
recitations: the other EveryAyah folders of the selection — with Saad al-Ghamdi's folder, named only «Ghamadi»,
matched to him by 75 %. «Hudhaify» (named only so) could not be measured — Ali al-Hudhaifi's timings cannot be
trusted — and was left out until **the author identified it on 2026-11-22 as Sheikh Ali al-Hudhaifi**: added then as
its own recitation (38), never a fallback (1.3.2, below). The script and its results are in the session record of
2026-11-22.

### Added after the first import (1.3.2, 2026-11-22 — history: now row 38 of `recitations.csv`)

| File | Bytes | SHA-256 | Origin | Licence | Checks |
| --- | ---: | --- | --- | --- | --- |
| `content/reviewed/recitations-added.csv` | 638 | `13afa3b27e9e42c66bc53de9cc23ed638a807fcea55730b081092d00635b9c77` | ours: recitation 38, EveryAyah's «Hudhaify» = Ali al-Hudhaifi (the author, 2026-11-22) | MIT (this project) | the same checks as 1.3.1: the folders in EveryAyah's list with their bitrate; the first and last ayah of every surah answered with audio (`audio-check.csv`); the reciter already in the catalogue |

### The radio stations (1.4.1, 2026-11-22 — history: since 2026-12-01 `R__02_Radios`, `radios.csv` with `station_id`)

| File | Bytes | SHA-256 | Origin | Licence | Checks |
| --- | ---: | --- | --- | --- | --- |
| `content/mp3quran/radios-ar.json` | 38,656 | `f99a1458914a30598a5304f1ad291b3e9c5b075889849f66bae8aedc0079487a` | `https://www.mp3quran.net/api/v3/radios?language=ar`, 2026-11-22 | mp3quran.net: «جميع الحقوق متاحة للجميع» | 177 channels, the same ids as the English list |
| `content/mp3quran/radios-en.json` | 25,970 | `2d173b944963f3ebf45a764029857130ef7f290dcb09570365c65c400686f25a` | `…/radios?language=eng`, 2026-11-22 | the same | the same address for every channel |
| `content/reviewed/radios.csv` | 12,379 | `7354848d69fe696662d26928b6674307552a74dfdc0589ec47f8648117dfcd7c` | ours: a decision for every channel — 127 of one reciter, 6 of several kept; 44 left out with the reason (programmes and translations: not recitation, speakers and books to be checked, §6.10; the Saudi Quran radio: the broadcaster's own publication of the stream not verified, §8.4; two streams that answered 404) | MIT (this project) | every channel decided, no decision without a channel |
| `content/reviewed/radio-check.csv` | 3,427 | `e7e10d30acc6fd0ba465d5b4860423f091bcf003b0a41a29f7d3f9bbaf3768d1` | ours: every kept stream requested on 2026-11-22 (first 8 KB read; up to four tries, the failing ones up to eight — mp3quran's server answers `500` at times) | MIT (this project) | every kept channel answered `200 audio/mpeg` |

### The incomplete moshafs, 2026-12-07 (the author: «التلاوات اللي فيها سور ناقصة — ضيفها عادي»)

Group C: **all 81 moshafs with fewer than 114 surahs**, rows 245 – 325 of `recitations.csv` (reciters 177 – 244), each with
its surahs listed (`recitation_surah`, 3,910 rows) — the app says which surahs a recitation has. 15 are in other riwayat,
listening only; riwayat 19 (هشام عن ابن عامر) and 20 (ابن جماز عن أبي جعفر) appear for the first time.

| What | Result |
| --- | --- |
| Audio | HEAD of every surah file: **3,910 files, all `200` with audio** — merged into `audio-check.csv` (3,901 for rows 245 – 322, then 9 for 323 – 325) |
| Timings | mp3quran has timings for two of them: moshaf 135 (113 surahs) and 137 (107) — 220 files, all pass; `timings/135.zip`, `137.zip` |
| Held, then added | three moshafs of women reciters (mp3quran 183, 184, 185 — 4, 1 and 4 surahs, 9 files checked) — held for the author's decision, added on his yes the same day (rows 323 – 325) |

### Fetched at run time — never a file here

| Source | What | How | Terms |
| --- | --- | --- | --- |
| HadeethEnc — `hadeethenc.com/api/v1` (no key) | the encyclopedia's categories, hadiths, grades, explanations, benefits, word meanings, references and published translations, in our languages that it publishes (21 of 22 — not Korean) | `HadeethEncSync`: one request a second; refreshed every 30 days; an incomplete answer refused; the SHA-256 of every answer stored | **written permission of 2026-11-22** (no unsuitable advertisements, no change of meaning, HadeethEnc.com credited); the author's decision the same day: database only, never in a repository |
| sunnah.com — `api.sunnah.com/v1` (key `SUNNAH_API_KEY`) | every collection, its books, chapters and hadiths, in every language the API gives (Arabic, English and any other), with every grade and who gave it | `SunnahComSync`: 4 requests a second, at most 4,500 a UTC day (their limit 5 / s, 5,000 / day) — it pauses and goes on the next day; a book refreshed after 25 days; a hadith without text refused; the SHA-256 of every text | **their e-mail of 2026-12-07**: our own copy required, refreshed at least monthly; credited «Sunnah.com» with a link to each hadith (`sunnah.com/urn/{urn}`); database only, never in a repository |
| Quran Foundation — Content API | the tafsirs of `content/reviewed/tafsirs.csv` (849 bytes, SHA-256 `7f58f30dc596cc833729739e014de83abb3e54f439eb0469a21a9d514e7ff521`: Ibn Kathir, al-Tabari, al-Qurtubi, al-Baghawi, al-Sa'di, al-Muyassar, al-Wasit) | `TafsirSync`: Content Sync (`/resources/sync`, snapshots), every 6 days; credentials only from the environment | their Developer Terms: Content Sync is the only permitted way to keep a copy, synced at least every 7 days; never in a public repository; «Quran data provided by Quran Foundation» |

## khizanat-almaajim — the Arabic dictionary (F52), since 1.10.0

| | |
| --- | --- |
| What | 52 classical dictionaries, 250,132 entries (eight books, 42,572 entries, until 1.11.0; 53 until «المحيط في اللغة» of الصاحب بن عباد was taken out on 2026-12-30): 20 of the language, 18 of the rare words of the Quran and the hadith, 8 of terms, 5 of topics, 1 colloquial. Their names: `tajweed-docs/docs/plan/dictionary-plan.md` §1 |
| From | <https://github.com/samt-qa/khizanat-almaajim> 1.1.0, commit `16bd03902e58a724b9d9d57f884a2461a4441ed7`; the 110 files and their SHA-256 in `content/reviewed/dictionaries.json` (ours, no text in it) |
| Licence | The project's structure CC BY 4.0. ⚠ The project states that the tashkeel and page numbers of a modern edition belong to its editor or publisher: **to settle before the public release** |
| Kept | In the database only — never a file in a repository, nor a copy of the database online |
| Not shown | The entries and passages of `content/reviewed/dictionary-hidden.json` (ours: numbers and places, no text), from five books of terms (R36, 2027-01-02) |
| Checked | 2026-12-25: every file's SHA-256 and every book's count at each import; all 256,051 texts stored then equal to the files; 49 books compared with another copy (`tajweed-docs/docs/plan/dictionary-plan.md` §1.1, §1.2). 73 entries have no text in the source and are left out |

## Quranic Arabic Corpus — the roots of the Quran's words (F52), since 1.12.0

| | |
| --- | --- |
| What | The root of each word of the Quran that has one: 49,968 of them, 1,642 roots. Nothing else of the corpus is kept |
| From | <https://corpus.quran.com>, version 0.4: `quranic-corpus-morphology-0.4.txt`, 6,309,503 bytes, SHA-256 `a1d12923815341face765083805d2148ed2d9f5cc3f7d6665219d887675d8c46`. Its page asks for an e-mail address, so the file is read from a public copy at one commit (`WORD_ROOTS_URL`); three public copies were the same, byte for byte |
| Licence | GNU General Public License, Copyright (C) 2011 Kais Dukes, with its own terms: the file may be copied but **not changed**; it may be used in any website or application that names it clearly with a link to <http://corpus.quran.com>. ☐ A question to its author before the public release |
| Kept | The file nowhere; the roots in the database only |
| Checked | 2026-12-26: the letters of all 77,429 words beside ours, no difference (in 2:181, 8:6, 13:37 and 37:130 it joins two words that our text separates); the rows in the database equal to the file. ⚠ The corpus gives its own accuracy as 99%; no reviewer has read the roots |

## QuranEnc — the meanings of the words (F34), since 1.13.0

| | |
| --- | --- |
| What | «معاني الكلمات», «من كتاب السراج في بيان غريب القرآن»: 6,109 words and phrases with their meanings, under 3,654 ayahs |
| From | <https://quranenc.com/ar/browse/arabic_seraj>, version 1.0.1 of 2026-12-19, through its API (key `arabic_seraj`), 114 requests, one a second. The API lists no version for it: the page's number is kept in `content/reviewed/word-meanings.json` with the text's SHA-256 `7e2b2e408f7b86b94e781d4e8e2c5dba7110f7303d53ebb0a02719b9d6ca09c8` |
| Licence | IslamHouse, 2026-12-05 and 2026-12-15: free to use, unchanged, free of charge, the source named with its version. ☐ Their answers do not name this work, and its page names no author: a question to them before the public release |
| Kept | In the database only |
| Checked | 2026-12-26: all 6,236 ayahs answered, each once; every line has a word and a meaning; 6,065 of the 6,109 phrases found in their ayah by a program, the others seen differ in spelling. ⚠ No qualified reviewer yet |

The second book, «غريب القرآن» of ابن قتيبة, is one of the dictionary's (above): only the places of its entries are new.

## OpenStreetMap — nearby mosques (F46), since 1.9.0

| | |
| --- | --- |
| What | The mosques of a half-degree square: `amenity=place_of_worship` with `religion=muslim` — nodes, and the centres of ways and relations |
| From | Overpass API, `https://overpass-api.de/api/interpreter` (`OSM_OVERPASS_URL`), asked by the running backend once per square and again after 30 days; one query at a time; at most `OSM_DAILY_CAP` (2,000) a day for the whole app — the public instance allows 10,000 a day in sum (wiki.openstreetmap.org/wiki/Overpass_API, read 2026-11-27) |
| Licence | © OpenStreetMap contributors, Open Database License 1.0 (openstreetmap.org/copyright). Our table is a derived database: offered under the ODbL through `/v1/mosques`; the credit on every screen that shows it |
| Kept | `osm_mosque_cell`, `osm_mosque` — never a file in a repository; no editor's name or id |
| Checked | 2026-11-29: square `60:62` (Cairo) — 610 mosques, their Arabic names as mapped; the first answer took 86 s |

## The Quran Foundation — surah name meanings, since 2026-11-29

`/api/v4/chapters?language=…` (scope `content.quran.read`, granted to the app): `translated_name` — the meaning of a
surah's name — in 12 of our languages (ru, es, it, fr, ur, id, zh, tr, bn, ms; checked 2026-11-29); English for the
others, which is not used. Kept in memory for a day only — never in the database or a file (their terms: a copy kept
longer than a week only through Content Sync).

## The Quran Foundation — the times of the words, since 2027-01-02

| | |
| --- | --- |
| What | When each word of each ayah is recited, in three recitations of theirs: 12 (al-Husary teaching), 9 (al-Minshawi murattal), 2 (Abdul Basit murattal) — the recordings we play from EveryAyah |
| Who made them | quran-align, © 2016 Collin Fair, **CC BY 4.0**, some corrected by the Quran Foundation. A page that uses them names both |
| How | Content Sync, resource `recitations:2,9,12` (`WordTimingSync`, at least every 7 days). The ordinary address of the recitations is for reading online: a copy made from it may not be kept longer than a week |
| Checks | Made by a machine, so each ayah is checked: as many words as our text, in order, none over another. An ayah that fails is not stored; a recitation with fewer than 6,000 good ayahs is refused whole |
| Where | The table `ayah_word_timing` only, never in a file of a repository |

## The Quran Foundation — translations of the meanings, since 1.10.0

Kept through Content Sync (`translations:<ids>`), like the tafsirs; the chosen list and why: `content/reviewed/translations.csv`
and `tajweed-docs/docs/data-sources/candidates-2026-11-27.md` §1.1 — each one reviewed by QuranEnc and checked on the
ayahs of the attributes. 2026-12-01: 18 languages × 6,236 ayahs synced from production. Piccardo (Italian, 153) left
out: his notes are merged into the ayah text in 916 ayahs on the Quran Foundation.

### Reciters added on 2026-12-01 (migration 1.11.1 — history: merged into the files above)

| File | Bytes | SHA-256 | What |
| --- | --- | --- | --- |
| `content/reviewed/recitations-2026-12-01.csv` | — | `e7286c92450f5fff7fdef72d2f86417e904b76e8d1e9f751b374e82d1e45ed8c` | the selection: 13 recitations of 9 reciters (ours) |
| `content/reviewed/audio-check-2026-12-01.csv` | — | `8b0e386e07481e2e98be3f51832350059226e719720b19edc202e67add3d966d` | HEAD of 2,425 files: every surah file of the 10 mp3quran moshafs, the first and last ayah of every surah of the 6 EveryAyah folders — all `200 audio/mpeg` |
| `content/mp3quran/timings/<5, 12, 61, 122, 217>/<surah>.json` and `timings/SHA256SUMS-2026-12-01` | 7,653,639 (570 files) | `b5fc9cd7a26e3ff24df0a1d2f7ee887384ad5d8d3acd65c011f108410e0076d9` (manifest) | `…/ayat_timing?surah=&read=`, 2026-12-01 — all 114 surahs of the 5 moshafs pass the timing rule |

mp3quran's reciter, riwayah and timing-reads lists of 2026-12-01 were byte for byte those of 2026-11-22, so the
migration reads the same checksummed files. The same-recording test of the EveryAyah folders (one middle ayah per
surah, its size and bitrate against mp3quran's timing, within 5%): al-Ajamy `ahmed_ibn_ali_al_ajamy_128kbps` 94% and
`Ahmed_ibn_Ali_al-Ajamy_64kbps_QuranExplorer.Com` 91% → fallbacks; `…_128kbps_ketaballah.net` 59%, al-Banna
`mahmoud_ali_al_banna_32kbps` 0% against the mujawwad → their own recitations; Jibreel (mp3quran without timings) →
its own. Left out: EveryAyah `warsh/warsh_Abdul_Basit_128kbps` — numbered by Warsh's ayah count, not Hafs's.

### Reciters added on 2026-12-01, second time (migration 1.11.2 — history: merged into the files above)

| File | SHA-256 | What |
| --- | --- | --- |
| `content/reviewed/recitations-2026-12-01b.csv` | `682ffb590af9cad0b6682b39da4bc55394060c04a4bddd2469979d59c151de88` | Ahmed Amer (203), Mustafa Ismail (125, 288) — the author's answer «أحمد محمد عامر» |
| `content/reviewed/audio-check-2026-12-01b.csv` | `7e50b295d5b2d33b9a42f9b724a7c67f5190dc5228411917b1ebc311c3982ee9` | HEAD of the 342 surah files (all `200 audio/mpeg`) and of EveryAyah `Mustafa_Ismail_48kbps` (87 of 228 missing) |
| `content/mp3quran/timings/<203, 288>/<surah>.json`, `timings/SHA256SUMS-2026-12-01b` | `26d0ecaa2dd54c02c0f7f33d3753535bdfc5e3aa497b5e0d60b54cf7bd0bdc51` (manifest) | 228 files, 3,062,507 bytes — all 114 surahs of both pass |

mp3quran's lists were again byte for byte those of 2026-11-22. EveryAyah `Mustafa_Ismail_48kbps` left out: 44 surahs
without their first or last ayah file, and another recording than the mujawwad (1 of 71 sampled ayahs within 5%).

### The recommended reciters, 2026-12-01 (migration 1.11.3 — history: merged into the files above)

| File | SHA-256 | What |
| --- | --- | --- |
| `content/reviewed/recitations-2026-12-01c.csv` | `3d795a6a969332e4e03f70e3b7da7c714b86ba45126fb2e6aae4f24c651a8d53` | 41 recitations of 24 reciters (29 mp3quran moshafs, 12 EveryAyah recitations) |
| `content/reviewed/audio-check-2026-12-01c.csv` | `531cb2c96095cf7793b0538a605605cac79d107a23ad891d278df02e58439409` | HEAD of 7,753 files — every surah file of the 29 moshafs, the first and last ayah of every surah of 20 EveryAyah folders; all audio |
| `content/mp3quran/timings/<17 moshafs>/<surah>.json`, `timings/SHA256SUMS-2026-12-01c` | `478a8a54a4bf6f47295bd945f262a984481152a83f9a17913e094e76f0214896` (manifest) | 1,938 files, 26,004,534 bytes |
| `content/reviewed/timing-exclusions-2026-12-01c.csv` | `40d91884f52fc24cda3798c2653db2b7b6ada4e58b6db5be9be1ef11314ba11b` | the four failing surahs: 62/4, 67/4, 67/27 (ayahs missing), 60/2 (the times of ayah 149) |

The same-recording test against mp3quran (≥ 90%): al-Juhani 99%, Naina 99%, Ayyub 128 kbps 92% → fallbacks (Ayyub
64 kbps 100% the same as his 128 kbps folder → a fallback too); al-Shatri 88 – 89%, Hani al-Rifai 88 – 89%, Ali Jaber
89%, al-Qasim 79%, Alafasy 74 – 75%, Bukhatir 74%, al-Qatami 26%, al-Budair 20%, Basfar 4 – 10%, Ayyub 32 kbps 7% →
their own recitations, a reciter's folders grouped when the same as each other (≥ 95%; Basfar 32 kbps 32% against
his other two — apart). Yasser Salamah: mp3quran has no timings to compare — apart. Left out:
`warsh/warsh_ibrahim_aldosary_128kbps` (Warsh numbering), `MultiLanguage/Basfar_Walk_192kbps` (a translation between
the ayahs).

### Every other complete moshaf, 2026-12-07 (the author: «ممكن تضيفهم كلهم»)

mp3quran's lists were again byte for byte those of 2026-11-22 (reciters, riwayat, timing reads — compared with the
live API on 2026-12-07). Added: **every complete moshaf (114 surahs) of the 196 mp3quran reciters not yet in the app** —
113 Hafs moshafs (group A) and 36 in other riwayat, listening only (group B), as listed in the documentation
repository (`docs/data-sources/reciters-and-ibtihalat-2026-12-06.md`). Recitations 96 – 244, reciters 49 – 176.
Moshafs with fewer surahs (group C, 81) are left out until the author decides.

| What | Result |
| --- | --- |
| Audio | HEAD of every surah file: **16,986 files, all `200` with audio** — merged into `content/reviewed/audio-check.csv` |
| Timings | mp3quran has timings for 64 of the Hafs moshafs: **7,296 files, 97.8 MB** fetched, zipped one per moshaf (`timings/<id>.zip`), each file's SHA-256 in `timings/SHA256SUMS` |
| The timing rule | 7,290 surahs pass; **6 fail**, listed in `content/reviewed/timing-exclusions.csv`: moshaf 1 (surahs 19, 36, 93 — the times of one ayah), 77 (38, 56 — the same), 87 (27 — the file is empty) |
| Labels | Four of Saber Abdel Hakam's moshafs (323, 324, 327, 328) write the riwayah a little differently («برواية …», two spaces, «-التوسط-»); `R__01_Reciters.labelAfterRiwayah` reads them as their riwayah, and the style is the label's last part (`styleOf`) — tested in `ImportRecitationsTest` |
| Riwayat | Seven riwayat appear for the first time (6, 8, 9, 10, 11, 16, 18). Riwayah 9 is named «قراءة يعقوب الحضرمي بروايتي رويس وروح», and 8, 10 and 18 name a way after the qari; `rawiAndQari` reads the rawi and the qari of both forms (tested) |

## «حصن المسلم» — the adhkar (F12) and their virtues (F29), since 1.7.0

The author's decision of 2026-12-07 (`tajweed-docs/docs/permissions/answers/04-hisn-almuslim-printed-notice-2026-12-07.md`):
no letter — the book's own notice lets anyone print and distribute it free of charge, without deletion, addition or
change; two sources, the Sheikh's official site and sunnah.com, both named on every screen and on the Sources page; the
book's own tashkeel, the fuller of the two.

| File | Bytes | SHA-256 | Origin | Licence | Checks |
| --- | ---: | --- | --- | --- | --- |
| `content/hisn-almuslim/hisn-almuslim.json` | 245,964 | `9d9f336ca6450414b4a46e3c84b678ee4ae99b00c5a2e14764c3b74cb9c72901` | «حصن المسلم من أذكار الكتاب والسنة», Sa'id ibn Ali ibn Wahf al-Qahtani — the official PDF of `binwahaf.com/ar/book/854/` (161 pages, SHA-256 `50d53982…cbb9`, downloaded 2026-12-07 with the author's permission, kept privately, never committed). Its text layer cannot be copied, but its fonts keep the name of every glyph: the text was rebuilt from those names (2026-12-08), nothing typed; three misplaced marks corrected against the page images; dhikr 76's two brackets printed the other way restored as dhikrs 70 and 99 print them. Compared with sunnah.com's `hisn`: 260 of 268 equal letter for letter, the other 8 explained (`tajweed-docs/docs/plan/adhkar-hisn-plan.md` §2) | the book's notice: free to print and distribute, unchanged | 134 parts, 267 adhkar, 314 footnotes each tied to its mark, 27 Quran passages (shown from Tanzil, never from the book's letters), 52 virtues — all checked by `V1_7_1` |
| `content/reviewed/hisn-repeat-counts.csv` | 921 | `c56d6509f365e3e9296c1b684b66eb575d408895165a90c5117d5750d7d1b83b` | Written in this project on 2026-12-08: the 22 adhkar with one count, each with the book's own words for it | MIT (this repository) | each count's words must be inside its dhikr's text |

## The duas (F23) and the ruqyah (F38), since 1.14.0, and the Names of Allah (F39), since 1.15.0

Three books of Sa'id ibn Ali ibn Wahf al-Qahtani, by the same printed notice as «حصن المسلم»: free to print and distribute,
without deletion, addition or change (`tajweed-docs/docs/plan/duas-ruqyah-plan.md` and `names-of-allah-plan.md`, approved 2026-12-26). The text is the digital
text of the printed editions in al-Maktaba al-Shamela, whose pages follow the print; nothing was typed by hand. The saved
pages and the official PDFs are kept privately, never committed.

| File | Bytes | SHA-256 | Origin | Licence | Checks |
| --- | ---: | --- | --- | --- | --- |
| `content/books/dua-kitab-sunnah.json` | 151,756 | `fd06dd4a4813905dca94434429edb245b5563c4736209073f49d4ee489a8f9e3` | «الدعاء من الكتاب والسنة», 21st edition, 1430H — [shamela.ws/book/30900](https://shamela.ws/book/30900) | the author's notice | 6 chapters, 215 items, 165 footnotes, 53 Quran passages, 1 count (`V1_14_1`). Duas 49 – 149 compared letter for letter with the official PDF of `binwahaf.com`; the references of 7 – 48 compared with it by eye |
| `content/books/ruqyah-kitab-sunnah.json` | 143,934 | `9b91c503ddbd41eecfd57074f033ceb167c2c56c78ad544fcec14db6957f22c4` | «العلاج بالرقى من الكتاب والسنة», مطبعة سفير، الرياض — [shamela.ws/book/96469](https://shamela.ws/book/96469) | the author's notice | 19 chapters, 170 items, 133 footnotes, 29 Quran passages, 2 counts (`V1_14_1`). Compared word by word with the 1408H edition and with the scans of the original book, then (2026-12-26) with the official PDF of `binwahaf.com/ar/book/1359` (the same pages; 5,900 words outside the ayahs, letters): no difference |
| `content/books/names-sharh.json` | 574240 | `a26266a27b9bc1261887646545d3205afcfb3d0bb9a7f707b33390e6c3c17bf4` | «شرح أسماء الله الحسنى في ضوء الكتاب والسنة», مطبعة سفير، الرياض — [shamela.ws/book/96493](https://shamela.ws/book/96493) | the author's notice | 83 chapters, 564 items, 592 footnotes, 373 Quran passages, 99 Names (`V1_15_1`). Compared letter by letter, both ways, with the official PDF of `binwahaf.com/ar/book/705` (136,851 letters: nothing missing on either side) and with the author's abridgement; 11 slips corrected |
| `names-zajjaj.json` (private folder, **not in the repository**) | 112779 | `6e3afd688acb813d4ba5083d164e1185d57482213d72ee92e2d5aed04c0a1414` | «تفسير أسماء الله الحسنى», الزجاج، تحقيق أحمد يوسف الدقاق، دار الثقافة العربية — [shamela.ws/book/6468](https://shamela.ws/book/6468) | OpenITI corpus 2025.1.9 ([doi](https://doi.org/10.5281/zenodo.17767721)), CC BY-NC-SA 4.0; the editor's notes left out, the ayahs from Tanzil | 98 chapters, 276 items, 44 Quran passages, 99 Names, no page numbers (`PrivateBookImport`). Compared word by word with OpenITI's second copy: only the spacing of «و» differs |
| `names-khattabi.json` (private folder, **not in the repository**) | 170928 | `b288dd7f61249645b823063368192559eb2f337adeaa2ee2e783f1b7358ee817` | «شأن الدعاء», الخطابي، تحقيق أحمد يوسف الدقاق، دار الثقافة العربية, pages 21 – 113 only (the Names) — [shamela.ws/book/95700](https://shamela.ws/book/95700) | the same | 94 chapters, 280 items, 113 Quran passages, 100 Names. No second copy to compare with: read whole, its ayahs compared with the mushaf |
| `adhkar-nawawi.json` (private folder, **not in the repository**) | 1385346 | `aa7b8b869afb7e5355bed6754c5cd5dd168c1a70e82172a6a178654112b907ee` | «الأذكار», النووي، تحقيق محيي الدين مستو، دار ابن كثير، ط 2, 1410 / 1990 — [shamela.ws/book/13566](https://shamela.ws/book/13566) | the same | 359 chapters in 23 parts, 1,507 items, 298 Quran passages (`PrivateBookImport`). Compared word by word with the five other copies of OpenITI: 242 slips corrected, each only where other copies agree against this one, and 12 places in or around an ayah; every change is in the file (`corrections`) |
| `tibb-nabawi.json` (private folder, **not in the repository**) | 887933 | `2511f09d5231bd875b3858e8fa12c52aae2f246fb27f6edd2fea697f7225abbd` | «الطب النبوي», ابن قيم الجوزية، دار الهلال، بيروت — [shamela.ws/book/23649](https://shamela.ws/book/23649) | the same | 195 chapters in its parts, 484 items, 115 Quran passages (`PrivateBookImport`). Compared word by word with the five other copies of OpenITI: 295 slips corrected, listed in the file; no tashkeel; no page of the print was seen |
| `fadail-quran.json` (private folder, **not in the repository**) | 342868 | `f097aef3d9d5f7ec69463dbdb2d49e3ea6306a9d97603ef156e906dec99b0e79` | «فضائل القرآن», ابن كثير، مكتبة ابن تيمية، ط 1، 1416 هـ — [shamela.ws/book/22800](https://shamela.ws/book/22800) | the same | 31 chapters, 238 items, 103 Quran passages (`PrivateBookImport`). Compared word by word with the one other copy (دار المعرفة، ط 2، 1407): 89 slips corrected, listed in the file; no tashkeel; whole, the weak narrations it quotes too (the author, 2026-12-27) |
| `kalim-tayyib.json` (private folder, **not in the repository**) | 176557 | `193b836d9968efc6a0387ac94c949026264ee2b74c6176f2957f7aed330ef692` | «الكلم الطيب», ابن تيمية، دار الفكر اللبناني، بيروت، ط 1، 1407 هـ — [shamela.ws/book/21578](https://shamela.ws/book/21578) | the same | 63 chapters, 263 items without numbers, 51 Quran passages (`PrivateBookImport`). Compared word by word with the two other copies (al-Albani's edition, and an abridged one): 150 corrections, listed in the file; the author's own takhrij is kept; no tashkeel |
| `dawat-kabir.json` (private folder, **not in the repository**) | 684616 | `0dc53b1e853b732663fa802f759e442f0ed809532d0d2dd7dff909102edb72a8` | «الدعوات الكبير», البيهقي، تحقيق بدر بن عبد الله البدر، غراس، الكويت، the first complete edition, 2009 — [shamela.ws/book/8970](https://shamela.ws/book/8970) | the same | 138 chapters in two volumes, 675 items (the hadiths numbered 1 – 671), 41 Quran passages (`PrivateBookImport`). Compared word by word with the one other copy, of an older incomplete edition: what stands in the new edition alone (about 13,500 words) could only be read; 125 corrections, listed in the file; no tashkeel, and the pages of the texts are not known |
| `fadail-nasai.json` (private folder, **not in the repository**) | 109898 | `f683dea19f429dfc68e9455c75c24d63cc8c9e945d72192fa2aa9221cd500df0` | «فضائل القرآن», النسائي: the book of that name in his «السنن الكبرى», تحقيق حسن عبد المنعم شلبي، مؤسسة الرسالة، بيروت، ط 1، 1421 هـ - 2001 م, volume 7 — [shamela.ws/book/8361](https://shamela.ws/book/8361) | the same | 62 chapters, 126 items (numbered 7922 – 8047), 18 Quran passages (`PrivateBookImport`). Compared word by word with the separate book of the same title (تحقيق فاروق حمادة، ط 2، 1413 / 1992: two copies of one text), whose copies leave out «صلى الله عليه وسلم»: four words corrected in five places, listed in the file; no tashkeel; the page is known for each chapter only |
| `yawm-nasai.json` (private folder, **not in the repository**) | 892385 | `521371db9309c53bc4cdadddeb4d314cf1ec4dcd7831f5194d2b8d59c2a20591` | «عمل اليوم والليلة», النسائي: the book of that name in his «السنن الكبرى», the same edition, volume 9, pages 5 – 419 — [shamela.ws/book/8361](https://shamela.ws/book/8361) | the same | 380 chapters, 1,175 items (1,170 numbered 9743 – 10913 as printed, one of them «9775/ 9776»; five texts have no number there), 71 Quran passages (`PrivateBookImport`). Compared word by word with three other editions: the separate book (تحقيق فاروق حمادة، ط 2، 1406), the «السنن الكبرى» of دار الكتب العلمية (1411 / 1991) and of دار التأصيل. 19 slips corrected, listed in the file; differences between the editions left as they are. No tashkeel; the page is known for the chapters only |
| `yawm-sunni.json` (private folder, **not in the repository**) | 705869 | `ba7940c301f4077f3b4ec84a987b9fc3efd3a7107e002c1886c775a284645534` | «عمل اليوم والليلة», ابن السني, تحقيق كوثر البرني، دار القبلة للثقافة الإسلامية ومؤسسة علوم القرآن، جدة / بيروت — [shamela.ws/book/13132](https://shamela.ws/book/13132) | the same | 700 chapters, 772 items (numbered 1 – 773 as printed: 130 and 131 stand in one text; 218 and 219 are not written, as the two copies give them to each other's hadith), 63 Quran passages (`PrivateBookImport`). Compared word by word with the corpus's other copy of the same edition (JK000943): 15 slips corrected in the copy, listed in the file; where the two copies differ in a narrator's name or a wording, the text is as the first copy has it; no tashkeel; the page is known for each chapter only |
| `wabil-sayyib.json` (private folder, **not in the repository**) | 605586 | `4d15a9410b60055db7ca501befe5b433a5dddd0631ebc8a34008b1ba8e1aaad5` | «الوابل الصيب من الكلم الطيب», ابن قيم الجوزية, تحقيق سيد إبراهيم، دار الحديث، القاهرة، الطبعة الثالثة، 1999 — [shamela.ws/book/216](https://shamela.ws/book/216) — OpenITI, 0751IbnQayyimJawziyya.WabilSayyib.Shamela0000216, checked against JK000069 and ShamAY0034420. 105 slips corrected (41 of them in the review of 2026-12-29), each proved by JK000069 at the same place, one by ShamAY0034420; written in the file. Obtained 2026-12-28 | CC BY-NC-SA 4.0 | 160 chapters, 1033 unnumbered texts, 142 Quran passages. Pages on chapters only. |
| `dua-tabarani.json` (private folder, **not in the repository**) | 1837433 | `1f524160e7bd9f5a042224344c1554732589606c0ae7bf4db57bf4292d3ad8b6` | «الدعاء», الطبراني, تحقيق مصطفى عبد القادر عطا، دار الكتب العلمية، بيروت، الطبعة الأولى، 1413 هـ — [shamela.ws/book/13016](https://shamela.ws/book/13016) — OpenITI, 0360Tabarani.Duca.Shamela0013016, checked word by word against JK000675 and Shia002067 (the same print) and ShamAY0033982 (another edition). 47 corrections, each written in the file. Left out: the ten chains through which the copy itself came down. Obtained 2026-12-29 | CC BY-NC-SA 4.0 | 346 chapters, 2251 texts numbered 1 – 2251 as printed, 303 Quran passages. Pages on chapters only. |
| `tibyan-nawawi.json` (private folder, **not in the repository**) | 298481 | `6ebb92e6e1c1e4abac5a39f6675699205b5f63466b4b8b4693ffb82a8ab4c82b` | «التبيان في آداب حملة القرآن», محيي الدين النووي, تحقيق محمد الحجار، دار ابن حزم، بيروت، الطبعة الثالثة، 1414 هـ - 1994 م — [shamela.ws/book/1969](https://shamela.ws/book/1969) — OpenITI, 0676Nawawi.Tibyan.Shamela0001969, checked word by word against Shia002636 (the same print) and JK000125 and ShamAY0034087 (the Damascus print of 1403 / 1983). 157 corrections, each written in the file. Left out: the editor's introduction, his 70 small headings, his notes and the numbers he gave to lists. Obtained 2026-12-29 | CC BY-NC-SA 4.0 | 122 chapters, 238 unnumbered texts, 117 Quran passages. Pages on chapters only. |
| `hadith-muwatta.json` (private folder, **not in the repository**) | 1576401 | `71a00653d3fc85b7e89b96e50b04293800911c776740b8198c510ccd193eaaea` | «موطأ الإمام مالك», مالك بن أنس، رواية يحيى بن يحيى الليثي، ترقيم محمد فؤاد عبد الباقي، دار إحياء التراث العربي، بيروت، 1406 هـ - 1985 م — [shamela.ws/book/1699](https://shamela.ws/book/1699) | the same | 61 books, 703 chapters, 1,891 texts (1,832 numbered), 133 Quran passages (`HadithBookImport`). What was compared and corrected: `tajweed-docs/docs/sessions/2026-12-27-muwatta-darimi-texts.md`; every change is in the file (`corrections`) |
| `hadith-darimi.json` (private folder, **not in the repository**) | 2093077 | `b769a9ff98af5d815d8a9eabd804cd4f8d2fb4c17e6bc4ce7c113868af29427f` | «سنن الدارمي», عبد الله بن عبد الرحمن الدارمي، تحقيق حسين سليم أسد الداراني، دار المغني، السعودية، ط 1، 1412 هـ - 2000 م — [shamela.ws/book/21795](https://shamela.ws/book/21795) | the same | an introduction and 23 books, 1,374 chapters, 3,546 texts (3,545 numbered), 168 Quran passages; the same checks and record |
| `nashr-asanid.json` (private folder, **not in the repository**) | 33178 | `be5e05046514be8c578945aab1343b55a9e1b3e27b61a2a4695c8d83b9411de9` | «النشر في القراءات العشر», ابن الجزري، تحقيق علي محمد الضباع، المطبعة التجارية الكبرى: the end of each reader's ways only, where his chain is given — [shamela.ws/book/22642](https://shamela.ws/book/22642) | the same | 10 chapters, 19 items, no passage of the Quran (`PrivateBookImport`). One copy in the corpus; its chains compared with «غاية النهاية»: 162 pairs of 175 stand there too (2027-01-02) |
| `sel-ghayat.json` (private folder, **not in the repository**) | 108229 | `2aa7949383fb821fdbc5c664f1a22371c5cdcb89c49488dfa3f95eb90166e7c2` | «غاية النهاية في طبقات القراء», ابن الجزري، عني بنشره ج. برجستراسر ١٣٥١هـ: 73 lives, each whole — [shamela.ws/book/12040](https://shamela.ws/book/12040) | the same | 73 chapters, 73 items (`PrivateBookImport`). Read whole; compared word by word with the corpus's second copy (JK010283), which differs in slips of its own and in the signs of the books; three lives that the first copy lacks are from the second. The signs («ع», «س ف ك») are the author's own. 2027-01-02 |
| `tahdid-dani.json` (private folder, **not in the repository**) | 348400 | `d3c6fa2456b2e52e3b34a42525a9c6243c056a543839fcbace3792be177ddbb4` | «التحديد في الإتقان والتجويد», أبو عمرو الداني, تحقيق غانم قدوري حمد، مكتبة دار الأنبار، بغداد، الطبعة الأولى ١٤٠٧هـ - ١٩٨٨م — [shamela.ws/book/26458](https://shamela.ws/book/26458) — OpenITI, 0444AbuCamrDani.TahdidFiItqan.Shamela0026458 and the page of the library read the same day; compared word by word with the read text of a scan of the later printing (دار عمار). 8 corrections, each written in the file. Left out: the copyist's closing lines. Obtained 2027-01-02 | the same | 42 chapters, 382 items, 907 Quran passages (`PrivateBookImport`), proved word by word against the copy |
| `muktafa-dani.json` (private folder, **not in the repository**) | 1379790 | `f7c9b88b703045bf045e803883f4ba898a05ee8601f1c428c354c58f82ae1a41` | «المكتفى في الوقف والابتدا», أبو عمرو الداني, تحقيق محيي الدين عبد الرحمن رمضان، دار عمار، الطبعة الأولى ١٤٢٢هـ - ٢٠٠١م — [shamela.ws/book/26461](https://shamela.ws/book/26461) — OpenITI, 0444AbuCamrDani.MuktafiFiWaqf.Shamela0026461 and the same page; compared with the scans of two other editions (المرعشلي and شرف). 57 corrections, each written in the file. Left out: the editor's numbers and the copyist's closing lines. An ayah read in another way than Hafs stays in the book's letters. Obtained 2027-01-02 | the same | 121 chapters, 1451 items, 4776 Quran passages (`PrivateBookImport`), proved word by word against the copy |
| `tamhid-jazari.json` (private folder, **not in the repository**) | 403546 | `eefe9cc5ca69fdd2bf0d83863090685c89d0add38dc5ff32256cfee60a6e246d` | «التمهيد في علم التجويد», شمس الدين ابن الجزري, تحقيق علي حسين البواب، مكتبة المعارف، الرياض، الطبعة الأولى ١٤٠٥هـ - ١٩٨٥م، مع مقابلة طبعة غانم قدوري حمد — [shamela.ws/book/8194](https://shamela.ws/book/8194) — OpenITI, 0833IbnJazari.TamhidFiCulumTajwid.Shamela0008194 and the same page; compared with the scans of two editions (البواب and غانم قدوري), from which some forty passages that the copy had dropped are restored. 112 corrections, each written in the file. The chapter of the letters is cut at each letter's own first words. Obtained 2027-01-02 | the same | 68 chapters, 596 items, 524 Quran passages (`PrivateBookImport`), proved word by word against the copy |
| `tuhfat-atfal.json` (private folder, **not in the repository**) | 20474 | `74588ec391f399a449690455de8484f0ba61e7e29455b5601416cf0d2e78006e` | «تحفة الأطفال والغلمان في تجويد القرآن», سليمان الجمزوري, نسخة المكتبة الشاملة، مع مقابلة نسخة مطبوعة ونسخة ويكي مصدر — [shamela.ws/book/9632](https://shamela.ws/book/9632) — OpenITI, 1208SulaymanJamzuriAffandi.TuhfatAtfal.Shamela0009632, with its vowels; compared with the corpus's second copy (JK000963), Arabic Wikisource and a printed copy. 9 corrections, each written in the file. Left out: the notes of الضباع. Obtained 2027-01-02 | the same | 10 chapters, 61 items, 0 Quran passages (`PrivateBookImport`), proved word by word against the copy |
| `jazariyya.json` (private folder, **not in the repository**) | 35540 | `2c0835ce0f8e0ac7f1d3a42ecb9e3ef615b0e4ed0c12b489b060bfd8c7da284e` | «منظومة المقدمة فيما يجب على قارئ القرآن أن يعلمه», ابن الجزري, تحقيق الدكتور أيمن رشدي سويد، الطبعة الرابعة ١٤٢٧هـ - ٢٠٠٦م — written from the pictures of its pages, [archive.org/details/jazar](https://archive.org/details/jazar), each half page enlarged and read again. Its imprint permits the printing to every Muslim, the original kept; the later print keeps its rights, so only this one is used. Left out: the editor's notes. Obtained 2027-01-02 | the printed permission (the author, R39) | 16 chapters, 109 verses and the basmala, 0 Quran passages (`PrivateBookImport`) |

The slips of the digital text (a wrong vowel, a missing letter, a stray bracket or quotation mark, an ayah's number) are corrected against the
print or the author's other books and **listed one by one in each file's `corrections`**. A quotation mark without its partner is corrected only where another copy,
or the same hadith in the hadith books, shows the place (`tajweed-docs/docs/sessions/2026-12-27-single-quotation-marks.md`). The three
duas that the official PDF of 2025 words differently were compared with the hadith books: 80 is whole here, as in Ibn Majah 3846
(the PDF drops a sentence); 104 differs in the spelling of «السموات» only; in 127 the PDF is right and the word is corrected
(«الْكَفَرَةَ», Musnad Ahmad 15492, al-Adab al-Mufrad 699, the original book, page 1198). Every phrase that also stands in the hadith
books of sunnah.com was compared with them in its vowels (2026-12-26, `V1_14_2`).
The same day every word, and every pair of words, of both books was compared with the hadith, tafsir and dictionary texts of
the database: five more vowel slips of the ruqyah (`V1_14_3`).

## How a new source file is added

1. The licence is read on the owner's site and recorded in the documentation repository (`docs/permissions/`).
2. The file is downloaded once (with the author's permission), never edited, and placed under `content/<owner>/`.
3. Its SHA-256 is written here and, through the import, in `content_source`; for the Quran files also in the import
   migration (as a constant it checks); for a catalogue file in `content/reviewed/catalogue.sha256`
   (`./gradlew catalogueSums`).
4. The import checks its counts before writing a row; a test compares what was stored with the file.

## The Quran Foundation — QCF V1 glyphs (mushaf 2), since 1.8.0

| | |
| --- | --- |
| What | The words of «QCF V1 — King Fahd Complex Mushaf 1405 hijri print» as glyphs of the 604 QCF V1 page fonts, with page, line and order — the letter shapes of the printed copy |
| How | Content Sync, resource `mushafs:2` (scope `content.sync.read`); a snapshot, then changes from the stored token; at least every 7 days (`QfMushafSync`, daily check) |
| Terms | The Quran Foundation's Developer Terms and their font guide (read 2026-11-27): an offline copy only through Content Sync; never in a repository; the fonts bundled with the app while the account is active, credited «Quran fonts provided by Quran Foundation», never offered on their own |
| First snapshot | 2026-11-27, production: 1 mushaf record, 604 page records, 83,665 word records (77,429 words, 6,236 numbers) |
| Checks | Every page 1 – 604; one number for every ayah; every line of theirs a text line of ours (`mushaf_line`) with the same ayahs, an ayah's number at the start of the next line allowed (566 lines) — all passed on the first snapshot |
| The fonts | Not stored here: the web fetches them at deploy (`tajweed-frontend/tools/fetch-qf-fonts.mjs`, 606 files, 48.1 MB) from `verses.quran.foundation` |
