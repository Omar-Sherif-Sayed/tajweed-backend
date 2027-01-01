# Settings (environment variables)

What changes from one computer to another. `application.properties` holds the same list with its comments; no secret is ever written in a file.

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
