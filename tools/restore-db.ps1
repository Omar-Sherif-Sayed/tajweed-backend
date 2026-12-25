<#
.SYNOPSIS
  Puts a copy made by backup-db.ps1 back into the local database.

.DESCRIPTION
  Start the container first (`docker compose up -d`) and stop the backend. A database that already has tables is left
  alone unless -Replace is given: then it is deleted, and the copy takes its place.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\restore-db.ps1
#>
param(
    # The copy; by default the newest one.
    [string] $File,
    # Deletes what the database holds now.
    [switch] $Replace,
    # Where the copies are kept.
    [string] $Folder = (Join-Path $PSScriptRoot '..\..\..\ai-agent-workspace\Tajweed\db-backups'),
    # The container and the database.
    [string] $Container = 'tajweed-postgres',
    [string] $Database = 'tajweed'
)
$ErrorActionPreference = 'Stop'

# Stops with a message when the last program failed.
function Assert-Success([string] $What) {
    if ($LASTEXITCODE -ne 0) { throw "$What failed (exit code $LASTEXITCODE)." }
}

if (-not $File) {
    $newest = Get-ChildItem $Folder -Filter 'tajweed-*.dump' | Sort-Object Name -Descending | Select-Object -First 1
    if (-not $newest) { throw "There is no copy in $Folder." }
    $File = $newest.FullName
}
$File = (Resolve-Path $File).Path

$tables = docker exec $Container psql -U tajweed -d $Database -Atc "select count(*) from pg_tables where schemaname = 'public'"
Assert-Success 'Reading the database'
if ([int] $tables -gt 0 -and -not $Replace) {
    throw "The database '$Database' already has $tables tables; nothing was changed. Give -Replace to delete them and restore $File."
}

$inside = '/tmp/tajweed-restore.dump'
try {
    docker cp -q $File "${Container}:$inside"
    Assert-Success 'Putting the copy into the container'
    # The copy is read before anything is deleted.
    docker exec $Container pg_restore --file=/dev/null $inside
    Assert-Success 'Reading the copy'
    if ($Replace) {
        docker exec $Container dropdb -U tajweed --force --maintenance-db=postgres $Database
        Assert-Success 'Deleting the old database (is the backend still running?)'
        docker exec $Container createdb -U tajweed --maintenance-db=postgres $Database
        Assert-Success 'Creating the database'
    }
    docker exec $Container pg_restore -U tajweed -d $Database --no-owner --exit-on-error --single-transaction $inside
    Assert-Success 'Restoring'
    docker exec $Container vacuumdb -U tajweed -d $Database --analyze-only --quiet
} finally {
    docker exec -u root $Container rm -f $inside
}
"Restored $File into '$Database'."
