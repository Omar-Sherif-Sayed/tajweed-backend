<#
.SYNOPSIS
  Runs the backend on this computer without an IDE, or restarts it with the code as it is now.

.DESCRIPTION
  Builds the application, stops the copy that is running (only this backend, whoever started it), and runs the new one
  in this window until it is closed. It runs from a copy of the jar, so that a later build does not touch it. A build
  that fails leaves the running copy as it is. The keys are read from the Windows user variables, as always; none is
  written here.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\run-backend.ps1
#>
param(
    # Runs the last built jar as it is.
    [switch] $NoBuild,
    # The port of the API.
    [int] $Port = 8080,
    # The container of compose.yaml.
    [string] $Container = 'tajweed-postgres'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$java = 'java'
if ($env:JAVA_HOME) { $java = Join-Path $env:JAVA_HOME 'bin\java.exe' }

# Runs a program and stops with a message when it fails. Windows PowerShell takes a program's ordinary messages for
# errors when the output goes to a file, so only the exit code decides.
function Invoke-Program([string] $What, [scriptblock] $Program) {
    $ErrorActionPreference = 'Continue'
    & $Program
    if ($LASTEXITCODE -ne 0) { throw "$What failed (exit code $LASTEXITCODE)." }
}

if (-not $NoBuild) {
    Invoke-Program 'The build' { & "$root\gradlew.bat" -p $root bootJar --console=plain }
}
$jar = Get-ChildItem "$root\build\libs\*.jar" | Where-Object Name -NotLike '*-plain.jar' |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $jar) { throw 'No jar in build\libs: run without -NoBuild.' }

# The database first: the container, and the port Docker gave it.
Invoke-Program 'Starting the database' { docker compose -f "$root\compose.yaml" up -d --wait }
$address = Invoke-Program 'Reading the port of the database' { docker port $Container 5432/tcp }
$databasePort = @($address)[0].Split(':')[-1]

# The running copy: refused when the port belongs to another program.
$listener = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue | Select-Object -First 1
if ($listener) {
    $old = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
    if ($old.CommandLine -notmatch 'tajweed-backend|TajweedApplication') {
        throw "Port $Port belongs to another program: $($old.Name) ($($old.ProcessId))."
    }
    Stop-Process -Id $old.ProcessId -Force -Confirm:$false
    Wait-Process -Id $old.ProcessId -Timeout 30 -ErrorAction SilentlyContinue
}

$folder = New-Item -ItemType Directory -Force "$root\build\run"
$copy = Join-Path $folder 'tajweed-backend-running.jar'
Copy-Item $jar.FullName $copy -Force

# The local container's own credentials, as in compose.yaml.
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:$databasePort/tajweed"
$env:SPRING_DATASOURCE_USERNAME = 'tajweed'
$env:SPRING_DATASOURCE_PASSWORD = 'tajweed_local_only'
$env:SERVER_PORT = $Port
Invoke-Program 'The backend' { & $java -jar $copy }
