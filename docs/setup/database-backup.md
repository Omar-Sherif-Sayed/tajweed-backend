# The local database's copy

The database is in the Docker volume `tajweed-backend_tajweed-postgres`. A container that breaks, or is deleted and made again, finds it there.
It is lost when the volume is deleted (`docker compose down -v`, «Purge data» in Docker Desktop) or Docker's own disk file is damaged. The copy is for that.

| | |
| --- | --- |
| Where | `ai-agent-workspace\Tajweed\db-backups\tajweed-<date>-<time>.dump`, outside every repository; the newest three are kept |
| What | the whole database, compressed (107 MB for 477 MB on 2026-12-25) |
| Never | into a repository or online: it holds texts that may be kept in the database only (Quran Foundation, sunnah.com, HadeethEnc, QuranEnc) |

**When:** only when the author asks for one (2026-12-27); no copy is made before a new version or an import.

**Make a copy** — also while the backend is working, about a minute:

```powershell
powershell -ExecutionPolicy Bypass -File tools\backup-db.ps1
```

**Put it back** — stop the backend, start the container, then restore the newest copy (another one: `-File <path>`):

```powershell
docker compose up -d
```

```powershell
powershell -ExecutionPolicy Bypass -File tools\restore-db.ps1
```

A database that already has tables is left alone; `-Replace` deletes it first. After Docker has lost its data, restore **before** starting the
backend: otherwise Flyway makes empty tables, and `-Replace` is needed.

**Tested on 2026-12-25** on a separate, temporary container: all 45 tables came back with the same number of rows; the ayahs' text and the waves
compared equal; a second restore was refused without `-Replace` and worked with it.

⚠ The copy is on the same disk as Docker (this machine has only `C:`). It does not help if the disk itself fails: for that, copy the newest file to an
external disk.
