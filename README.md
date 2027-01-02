# tajweed-backend

The public, read-only REST API of **تجويد - القرآن الكريم وعلومه — Tajweed - The Noble Quran and Its Sciences**:
a free Islamic application for the web, Android and iPhone. No login, no accounts, no advertisements, no tracking.
It serves verified content to the three clients in 22 languages.

The whole product — its rules, decisions, design and plan — is described in the documentation repository:
<https://github.com/tajweedforall/tajweed-docs>.

## What it does today

| Endpoint | What it returns |
| --- | --- |
| `GET /v1/app-info` | the application's name, author, API version and the 22 languages, in the language of `Accept-Language` |
| `GET /v1/surahs` | the 114 surahs: Arabic and transliterated names, Makki / Madani, order of revelation, ayahs, first page |
| `GET /v1/surahs/{surah}/ayahs` | a surah and all its ayahs — the text exactly as Tanzil writes it — and the text's source |
| `GET /v1/surahs/{surah}/ayahs/{ayah}` | one ayah with its page, juz, hizb, quarter and sajdah |
| `GET /v1/pages/{page}` | a page of the Madinah mushaf (1 – 604): its ayahs and its 15 lines as printed (1405H) |
| `GET /v1/juzs` | where each of the 30 juz starts |
| `GET /v1/quran-search?q=…` | one search box: words with or without tashkeel (the ayahs that contain them, with the words to highlight, page by page), a surah name (Arabic or Latin), or a reference (`2:255`, «البقرة 255») |
| `GET /v1/reciters` · `GET /v1/reciters/names` · `GET /v1/reciters/{id}` | the reciters, each with his recitations: the riwayah said plainly (its name, rawi and qari; *listening only* when it is not Hafs, the riwayah of the displayed text), the style, how many surahs, whether ayah timings exist |
| `GET /v1/recitations/{id}` | one recitation: the surahs it holds, its audio sources in the order a player tries them (with their daily health check), its credits |
| `GET /v1/recitations/{id}/surahs/{surah}/timings` | when each ayah starts and ends in the surah file (mp3quran's timings, checked against the Tanzil ayah count) |
| `GET /v1/recitations/{id}/surahs/{surah}/waveform` | how loud the surah file is, ten values a second, for a seek bar; the file is read once, when it is first asked for (`202` meanwhile), and only its loudness is kept |
| `GET /v1/radios` · `GET /v1/radios/{id}` | Quran radio stations — recitation only: 127 channels of one reciter and 6 of several, from mp3quran; the riwayah where the channel names it; streams with their daily health check |
| `GET /v1/surahs/{n}/translations` | a surah's translations of the meanings in the request's language — from QuranEnc's API (20 languages) and the Quran Foundation's Content Sync (18), each with its source, version and footnotes |
| `GET /v1/mosques?cell=60:62` | the mosques of a half-degree square from OpenStreetMap (© OpenStreetMap contributors, ODbL) — the client asks for the squares around the visitor, so the server never learns the place |
| `GET /v1/hadith-categories` · `GET /v1/hadith-categories/{id}/hadiths` · `GET /v1/hadiths/{id}` | HadeethEnc's encyclopedia (with their permission): categories, hadiths with grade, explanation, benefits, word meanings and references, in Arabic and in the published translation of the request's language — fetched into the database and refreshed every 30 days |
| `GET /v1/hadith-collections` · `GET /v1/hadith-collections/{name}/books` · `GET /v1/hadith-collections/{name}/books/{book}/hadiths` | the books of hadith from sunnah.com's API (with its key): al-Bukhari, Muslim, Abu Dawud, al-Tirmidhi, al-Nasa'i, Ibn Majah and others, every language and every grade it gives; after them Malik's Muwatta and the Sunan of al-Darimi in Arabic, each from its own edition (`edition`), when the private folder holds them |
| `GET /v1/hadith-collections/search?q=` · `GET /v1/hadiths/search?q=` | a search in every book, one book or one of its chapters, and in the encyclopedia: by words, a phrase or a hadith's number |
| `GET /v1/hadith-collections/names-of-allah` | the Names of Allah as the narrations of al-Tirmidhi and Ibn Majah list them, each with its hadith and grades |
| `GET /v1/hadith-collections/explanations/{key}` | what the books say of a hadith, each apart: HadeethEnc's short explanation in the visitor's language, Ibn Hajar's «فتح الباري» on al-Bukhari, al-Nawawi on Muslim; the key is the hadith's `explained` |
| `GET /v1/adhkar/chapters` · `GET /v1/adhkar/chapters/{number}` · `GET /v1/adhkar/virtues` · `GET /v1/adhkar/search?q=&book=` | the adhkar of «حصن المسلم» by Sa'id ibn Ali ibn Wahf al-Qahtani — every chapter and dhikr as printed in the author's official PDF, with its takhrij, its count, its page and its link on sunnah.com; the Quran inside it from the Tanzil text; the virtues the book states; a search in its texts and in those of al-Nawawi's «الأذكار», one book or both |
| `GET /v1/books` · `GET /v1/books/{code}/chapters/{number}` · `GET /v1/books/search?q=&kind=&book=` (without `kind`: every book, «حصن المسلم» among them) | the duas, the ruqyah and the Names of Allah: «الدعاء من الكتاب والسنة», «العلاج بالرقى من الكتاب والسنة» and «شرح أسماء الله الحسنى في ضوء الكتاب والسنة» by Sa'id ibn Ali ibn Wahf al-Qahtani, as printed, with their takhrij; the Quran inside them from the Tanzil text. The Names also in «تفسير أسماء الله الحسنى» of al-Zajjaj and «شأن الدعاء» of al-Khattabi, the adhkar in «الأذكار» of al-Nawawi, «الكلم الطيب» of Ibn Taymiyyah, the two books «عمل اليوم والليلة» of al-Nasa'i and Ibn al-Sunni, and «الوابل الصيب» of Ibn al-Qayyim, the duas in «الدعوات الكبير» of al-Bayhaqi and «الدعاء» of al-Tabarani, the ruqyah in «الطب النبوي» of Ibn al-Qayyim and the virtues in «فضائل القرآن» of al-Nasa'i, «فضائل القرآن» of Ibn Kathir and «التبيان في آداب حملة القرآن» of al-Nawawi, and the books of knowledge on death and the hereafter («البعث والنشور» of al-Bayhaqi, «التذكرة» of al-Qurtubi, «حادي الأرواح» of Ibn al-Qayyim, «التخويف من النار» and «أهوال القبور» of Ibn Rajab) and on the Prophet ﷺ and the prophets («السيرة النبوية» of Ibn Hisham, «زاد المعاد» of Ibn al-Qayyim, «قصص الأنبياء» of Ibn Kathir, «تاريخ الخلفاء» of al-Suyuti), when `NAME_BOOKS_FOLDER` names the private folder of their files (OpenITI, CC BY-NC-SA 4.0; not in this repository) |
| `GET /v1/topics` · `/v1/topics/names` · `/v1/topics/{code}` · `/v1/topics/{code}/stations/{position}` · `/v1/topics/{code}/ayahs?surah=` | «أبواب العلم»: a subject as a path of stations — its ayahs with «التفسير الميسر», then the chapters of the books of hadith, whole, and the titles of the scholars' chapters — and the ayahs whose explanation names it |
| `GET /v1/lives` · `/v1/lives/names` · `/v1/lives/{part}` · `/v1/lives/{part}/{code}` · `/v1/lives/passages/{surah}/{from}/{to}` | «السير»: the 25 prophets the Quran names, the Seerah in 54 events, the Companions with the Rightly Guided Caliphs, and the scholars — each with its ayahs, its chapters of hadith and its chapters in the scholars' books, by their own titles |
| `GET /v1/tafsirs` · `GET /v1/surahs/{n}/ayahs/{a}/tafsirs` · `GET /v1/tafsirs/{id}/surahs/{n}/ayahs/{a}` | the tafsirs (Ibn Kathir, al-Tabari, al-Qurtubi, al-Baghawi, al-Sa'di, al-Muyassar, al-Wasit) — synced from the Quran Foundation every 6 days when its keys are set |
| `GET /v1/dictionaries` · `/v1/dictionaries/search?q=…` · `/v1/dictionaries/roots?letter=…` · `/v1/dictionaries/{book}/entries/{number}` | 52 classical Arabic dictionaries in five kinds (لسان العرب، القاموس المحيط، تاج العروس، تهذيب اللغة، المفردات، النهاية …): search by root, title, word or sentence, with or without tashkeel, in one book or all, with the words to highlight; each entry whole, with its volume and page and the same root in the other books — read once from [khizanat-almaajim](https://github.com/samt-qa/khizanat-almaajim) when `DICTIONARY_IMPORT_ON_START=true` |
| `GET /v1/surahs/{surah}/ayahs/{ayah}/roots` · `/v1/dictionaries/{book}/entries/{number}/ayahs?page=…` | From a word of an ayah to its root in the dictionary, and from an entry to the ayahs that have its root. The roots are those of the [Quranic Arabic Corpus](https://corpus.quran.com) 0.4 (Kais Dukes), read once when `WORD_ROOTS_IMPORT_ON_START=true` |
| `GET /v1/surahs/{surah}/ayahs/{ayah}/meanings` | The meanings of an ayah's difficult words, in Arabic: «معاني الكلمات» of [QuranEnc.com](https://quranenc.com/ar/browse/arabic_seraj), then «غريب القرآن» of ابن قتيبة from the dictionary; read once when `WORD_MEANINGS_LOAD_ON_START=true` |
| `GET /v1/content-version` | a fingerprint of the content's sources — the apps refresh their copies when it changes |
| `GET /actuator/health` | `UP` when the application and its database are working |
| `GET /swagger-ui.html` · `GET /v3/api-docs` | the API's documentation and its OpenAPI contract |

How the web, Android and iPhone clients use these endpoints — caching, errors, the reader, search, playback and
failover — is in [`docs/api/client-guide.md`](docs/api/client-guide.md). The phones ship the Quran offline as a SQLite
file this repository builds: `./gradlew quranBundle` → `build/bundle/tajweed-quran.sqlite` (also kept by CI as the
artifact `quran-bundle`).

Every answer is wrapped in the same envelope:

```json
{ "success": true, "code": "OK", "message": "Success", "data": { "...": "..." } }
```

An error has `"success": false`, an error `code` (for example `NOT_FOUND_PATH`) and a `message` in the requested
language. The language comes from the `Accept-Language` header — `ar` (the default), `en`, `ru`, `es`, `de`, `it`,
`fr`, `ur`, `hi`, `ko`, `id`, `ja`, `zh`, `tr`, `bn`, `fa`, `ms`, `sw`, `ha`, `pt`, `ps`, `uz`.

## The Quran text

The text is the **Tanzil Quran Text (Uthmani, 1.1)** — <https://tanzil.net> — under Creative Commons Attribution 3.0:
it is copied verbatim and never changed. The file is checked by its SHA-256 before it is imported, and a test compares
every stored ayah with it. Page, juz and quarter positions come from Tanzil's metadata (the quarter at 15:49 follows
the printed Madinah mushaf). Details: `docs/data-sources/README.md` and `docs/database/README.md`.

## Built with

Java 25 · Spring Boot 4.2 · PostgreSQL 18 with Flyway · springdoc-openapi · Bucket4j (rate limiting) · JUnit, AssertJ,
Mockito, Testcontainers, ArchUnit · Gradle. The versions and the reason for each library are in `AGENTS.md` and in
the documentation repository's `docs/plan/backend-plan.md`.

## Run it on your computer — step by step

1. Install **JDK 25** and **Docker Desktop**, and start Docker Desktop. Optional: **ffmpeg**, for the wave of the seek bar.
2. Get the code: `git clone git@github.com:tajweedforall/tajweed-backend.git` and open the folder.
3. Start the application: `./gradlew bootRun` (on Windows `gradlew.bat bootRun`). The first time, Gradle downloads
   itself and the libraries. Spring Boot then starts a local PostgreSQL 18 in Docker (from `compose.yaml`), creates
   the tables with Flyway and listens on port 8080.
4. Try it: open <http://localhost:8080/v1/app-info>, or with a language:
   `curl -H "Accept-Language: en" http://localhost:8080/v1/app-info`.
5. The documentation page: <http://localhost:8080/swagger-ui.html>.
   On Windows, `powershell -ExecutionPolicy Bypass -File tools\run-backend.ps1` runs it, or restarts it with the code as it
   is now, without an IDE.
6. Stop with `Ctrl+C`; `docker compose stop` stops the local database (its data stays in a Docker volume).
   To copy it out of Docker or put it back: [`docs/setup/database-backup.md`](docs/setup/database-backup.md).

On the author's Windows machine two settings are needed first — see `AGENTS.md`, "Build, test, run".

## Tests

| Command | What it runs |
| --- | --- |
| `./gradlew build` | compiling, the unit tests (no database), the Javadoc checks, the architecture rules |
| `./gradlew integrationTest` | the tests on a real PostgreSQL 18 in Docker; it also rewrites `docs/api/openapi.yaml` |
| `./gradlew liveTest` | by hand only: the real Quran Foundation (keys from the environment — [`docs/setup/quran-foundation-keys.md`](docs/setup/quran-foundation-keys.md)) and HadeethEnc; prints counts only |
| `./gradlew jacocoTestReport` | the coverage report: `build/reports/jacoco/test/html/index.html` |

Every class, method and field carries a Javadoc comment; the build fails when one is missing.

## Run it in production

Build the image with `docker build -t tajweed-backend .` and run it with the database settings as environment
variables. The settings:

| Variable | Meaning | Default |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | the database | — (required) |
| `CORS_ORIGINS` | the web application's addresses, comma-separated | `http://localhost:4200,http://localhost:4201,http://localhost:24201` (the web on this computer) |
| `RATE_LIMIT_PER_MINUTE` | requests one client may send each minute | `120` |
| `AUDIO_HEALTH_ENABLED`, `AUDIO_HEALTH_CRON`, `AUDIO_HEALTH_TIMEOUT` | the daily check of the audio sources: on or off, when (Spring cron, UTC), how long one request may take | `true`, `0 30 3 * * *`, `20s` |
| `FFMPEG_PATH`, `WAVEFORM_ENABLED`, `WAVEFORM_TIMEOUT`, `WAVEFORM_STALL`, `WAVEFORM_RETRY_AFTER`, `WAVEFORM_RECHECK_AFTER`, `WAVEFORM_QUEUE_CAPACITY`, `WAVEFORM_PARALLEL` | the seek bar's loudness: the ffmpeg program (without it the bar is plain), on or off, the time limit of a file, how long its sound may stop arriving, the pause after a failure, the age at which a file is compared again, how many may wait, how many are read at the same time | `ffmpeg`, `true`, `15m`, `60s`, `1h`, `30d`, `50`, `1` |
| `HADEETHENC_SYNC_ENABLED`, `HADEETHENC_SYNC_CRON`, `HADEETHENC_SYNC_DELAY`, `HADEETHENC_REFRESH_AFTER` | HadeethEnc's sync: on or off, the daily look, the pause between requests, the refresh age | `true`, `0 0 2 * * *`, `1s`, `30d` |
| `QF_CLIENT_ID`, `QF_CLIENT_SECRET`, `QF_ENV` | the Quran Foundation's keys (never in a file) and `prelive` / `production`; without the keys the tafsirs stay empty | —, —, `prelive` |
| `QF_SYNC_ENABLED`, `QF_SYNC_CRON`, `QF_REFRESH_AFTER` | the tafsir and mushaf syncs: on or off, the daily look, the refresh age (their limit is 7 days) | `true`, `0 30 2 * * *`, `6d` |
| `QF_SYNC_ON_START` | run the due Quran Foundation syncs once the server has started (a new database) | `false` |
| `OSM_ENABLED`, `OSM_OVERPASS_URL`, `OSM_REFRESH_AFTER`, `OSM_DAILY_CAP`, `OSM_TIMEOUT` | nearby mosques: OpenStreetMap's Overpass, asked once per half-degree square and kept 30 days, at most 2,000 queries a day | `true`, overpass-api.de, `30d`, `2000`, `120s` |
| `SERVER_FORWARDEDHEADERSSTRATEGY` | `native` when the API runs behind a reverse proxy | `none` |
| `SWAGGER_UI_ENABLED`, `API_DOCS_ENABLED` | the documentation page and the OpenAPI document | `true` |

No secret is ever written in this repository; it is public.

## Found a mistake?

Open an issue: <https://github.com/tajweedforall/tajweed-backend/issues>. The texts in the 21 languages other than
Arabic are translated by the project; corrections from readers are welcome.

## Licence

The code is under the MIT licence (`LICENSE`). Content served by the API keeps its own licence, named in the
application's Sources section.
