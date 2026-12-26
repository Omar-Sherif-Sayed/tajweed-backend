<#
.SYNOPSIS
  Copies the local database out of Docker into one compressed file, and keeps the newest copies.

.DESCRIPTION
  The database lives in a Docker volume: it survives a broken or deleted container, but not the loss of Docker's own
  data. The copy is a consistent picture even while the backend is working. It holds texts that may be kept in the
  database only (Quran Foundation, sunnah.com, HadeethEnc, QuranEnc), so it never goes into a repository or online
  - except the author's own private Google Drive, never shared (his decision, 2026-12-26).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\backup-db.ps1
#>
param(
    # Where the copies are kept; by default a private folder beside the repositories' workspace.
    [string] $Folder = (Join-Path $PSScriptRoot '..\..\..\ai-agent-workspace\Tajweed\db-backups'),
    # How many copies are kept; older ones are deleted after the new one has been checked.
    [int] $Keep = 3,
    # The container and the database.
    [string] $Container = 'tajweed-postgres',
    [string] $Database = 'tajweed'
)
$ErrorActionPreference = 'Stop'

# Stops with a message when the last program failed.
function Assert-Success([string] $What) {
    if ($LASTEXITCODE -ne 0) { throw "$What failed (exit code $LASTEXITCODE)." }
}

New-Item -ItemType Directory -Force $Folder | Out-Null
$Folder = (Resolve-Path $Folder).Path
$free = (Get-Item $Folder).PSDrive.Free
if ($free -lt 1GB) { throw "Less than 1 GB is free on the disk of $Folder; no copy was made." }

$name = 'tajweed-{0}.dump' -f (Get-Date -Format 'yyyy-MM-dd-HHmmss')
$inside = "/tmp/$name"
$file = Join-Path $Folder $name
try {
    docker exec $Container pg_dump -U tajweed -d $Database --format=custom --no-owner --file=$inside
    Assert-Success 'pg_dump'
    # Reading the whole copy finds a damaged one now, not on the day it is needed.
    docker exec $Container pg_restore --file=/dev/null $inside
    Assert-Success 'Reading the copy back'
    $sum = (docker exec $Container sha256sum $inside).Split(' ')[0]
    docker cp -q "${Container}:$inside" "$file.part"
    Assert-Success 'Taking the copy out of the container'
    if ((Get-FileHash "$file.part" -Algorithm SHA256).Hash -ne $sum) { throw 'The copy differs from the one in the container.' }
    Move-Item "$file.part" $file
} finally {
    docker exec $Container rm -f $inside
    if (Test-Path "$file.part") { Remove-Item "$file.part" }
}

Get-ChildItem $Folder -Filter 'tajweed-*.dump' | Sort-Object Name -Descending | Select-Object -Skip $Keep | Remove-Item
'{0}  {1:N0} MB' -f $file, ((Get-Item $file).Length / 1MB)
