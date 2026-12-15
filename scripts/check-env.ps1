<#
  Portfolio Tracker - environment check script (S0-1 step 6)
  Purpose: verify with one command, at the start of a work session, that the development environment is ready.
  Run (from the project root):
      powershell -ExecutionPolicy Bypass -File scripts\check-env.ps1
      powershell -ExecutionPolicy Bypass -File scripts\check-env.ps1 -EnvFile .env.scenario
  Exit code: 1 if any [FAIL], otherwise 0.
  Security: values from the env file are never printed; only key names.
#>
param(
    [string]$EnvFile = '.env'   # a different file can be given for test scenarios without touching the real .env
)

# Note: $ErrorActionPreference = 'Stop' is deliberately NOT used. In PowerShell 5.1, programs that write
# to stderr (e.g. java -version) raise an error by themselves when their output is captured with 2>&1.

$script:failureCount = 0
# Keys the app needs in .env for local runs. To be finalised in S0-3 (Docker Compose design).
$requiredKeys = @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')

# Writes a single check result in a fixed, coloured format and counts failures.
function Write-Result([string]$status, [string]$message) {
    $colors = @{ 'OK' = 'Green'; 'WARN' = 'Yellow'; 'FAIL' = 'Red'; 'SKIP' = 'DarkGray' }
    Write-Host ('[{0}] {1}' -f $status, $message) -ForegroundColor $colors[$status]
    if ($status -eq 'FAIL') { $script:failureCount++ }
}

# Reads the env file as KEY=VALUE. Same rule as Java properties: leading spaces of a value are dropped,
# trailing spaces are part of the value (the script sees what the application sees).
function Read-EnvFile([string]$path) {
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $path -Encoding UTF8) {
        $content = $line.TrimStart()
        if ($content -eq '' -or $content.StartsWith('#')) { continue }   # empty line or comment
        $separator = $content.IndexOf('=')
        if ($separator -lt 1) { continue }                               # not KEY=VALUE
        $key = $content.Substring(0, $separator).Trim()
        $values[$key] = $content.Substring($separator + 1).TrimStart()
    }
    return $values
}

# --- 1) JDK 21: checks the same java that mvnw uses (JAVA_HOME if set, otherwise the one on PATH) ---
function Test-Jdk {
    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
    if (-not (Get-Command $java -ErrorAction SilentlyContinue)) {
        Write-Result 'FAIL' 'JDK: java not found (JAVA_HOME or PATH)'
        return
    }
    $output = (& $java -version 2>&1 | Out-String)   # java prints its version to stderr
    if ($output -match 'version "(\d+)[^"]*"') {
        $major = [int]$Matches[1]
        if ($major -eq 21) { Write-Result 'OK' 'JDK 21' }
        else { Write-Result 'FAIL' "JDK: version $major found, 21 expected" }
    } else {
        Write-Result 'FAIL' 'JDK: version could not be read'
    }
}

# --- 2) Docker: the engine must be running for Testcontainers (tests) and Compose (local run) ---
function Test-Docker {
    if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
        Write-Result 'FAIL' 'Docker: docker command not found'
        return $false
    }
    $serverVersion = & docker info --format '{{.ServerVersion}}' 2>$null
    if ($LASTEXITCODE -eq 0 -and $serverVersion) {
        Write-Result 'OK' "Docker engine running ($serverVersion)"
        return $true
    }
    Write-Result 'FAIL' 'Docker: engine not running (is Docker Desktop open?) - required for tests'
    return $false
}

# --- 3) Docker Compose: one-command local run (S0-3) ---
function Test-DockerCompose([bool]$dockerAvailable) {
    if (-not $dockerAvailable) {
        Write-Result 'SKIP' 'Docker Compose: not checked because Docker is not available'
        return
    }
    $composeVersion = & docker compose version --short 2>$null
    if ($LASTEXITCODE -eq 0 -and $composeVersion) { Write-Result 'OK' "Docker Compose $composeVersion" }
    else { Write-Result 'FAIL' 'Docker Compose: plugin not available (docker compose version failed)' }
}

# --- 4) env file: optional (tests do not need it); if present, every required key must be filled ---
function Test-EnvFile {
    if (-not (Test-Path -LiteralPath $EnvFile -PathType Leaf)) {
        Write-Result 'WARN' "${EnvFile}: file missing (needed only for running the app locally; tests do not need it)"
        return
    }
    $values = Read-EnvFile $EnvFile
    $missing = @($requiredKeys | Where-Object { -not $values[$_] })
    if ($missing.Count -gt 0) {
        Write-Result 'FAIL' ("${EnvFile}: missing or empty: " + ($missing -join ', '))
        return
    }
    Write-Result 'OK' ("${EnvFile}: " + ($requiredKeys -join ', ') + ' defined')   # names only, never values
}

# --- 5) .gitignore: the file holding real secrets must stay out of Git ---
function Test-GitIgnore {
    if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
        Write-Result 'FAIL' 'Git: git command not found'
        return
    }
    & git check-ignore -q -- $EnvFile 2>$null   # the file need not exist; the rule is checked
    if ($LASTEXITCODE -eq 0) { Write-Result 'OK' ".gitignore: $EnvFile is excluded" }
    else { Write-Result 'FAIL' ".gitignore: $EnvFile is NOT excluded - risk of leaking secrets" }
}

# --- 6) Node 24: needed only for frontend development (Maven downloads its own Node) -> WARN ---
function Test-Node {
    if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
        Write-Result 'WARN' 'Node: not found (needed only for npm run dev)'
        return
    }
    $version = (& node --version 2>$null)
    if ($version -match '^v24\.') { Write-Result 'OK' "Node $version" }
    else { Write-Result 'WARN' "Node: $version found, 24 expected (needed only for npm run dev)" }
}

# --- Main flow: run in the project root, then return to the caller's folder ---
Push-Location (Split-Path -Parent $PSScriptRoot)   # script lives in scripts\; project root is one level up
try {
    Write-Host 'Portfolio Tracker - environment check' -ForegroundColor Cyan
    Test-Jdk
    $dockerAvailable = Test-Docker
    Test-DockerCompose $dockerAvailable
    Test-EnvFile
    Test-GitIgnore
    Test-Node
} finally {
    Pop-Location
}

if ($script:failureCount -eq 0) {
    Write-Host 'Environment ready.' -ForegroundColor Green
    exit 0
}
Write-Host "$($script:failureCount) check(s) failed." -ForegroundColor Red
exit 1