$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$url = 'http://127.0.0.1:8080'
$pidFile = Join-Path $projectRoot 'target\study-companion.pid'

try {
    $health = Invoke-RestMethod -Uri "$url/health" -TimeoutSec 2 -ErrorAction Stop
    if ($health.status -eq 'ok') {
        Start-Process $url
        Write-Host "Study Companion is already running at $url"
        exit 0
    }
} catch { }

$javaHome = $env:JAVA_HOME
$mavenCommand = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
$cachedTools = Join-Path $env:LOCALAPPDATA 'Temp\study-companion-build-tools'
if (Test-Path $cachedTools) {
    $cachedJdk = Get-ChildItem -LiteralPath $cachedTools -Directory -Filter 'jdk-21*' -ErrorAction SilentlyContinue | Select-Object -First 1
    $cachedMaven = Get-ChildItem -LiteralPath $cachedTools -Directory -Filter 'apache-maven-*' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($cachedJdk -and $cachedMaven) {
        $javaHome = $cachedJdk.FullName
        $mavenCommand = Join-Path $cachedMaven.FullName 'bin\mvn.cmd'
    }
}

if (-not $javaHome -or -not (Test-Path (Join-Path $javaHome 'bin\java.exe'))) {
    $java = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($java) { $javaHome = Split-Path -Parent (Split-Path -Parent $java.Source) }
}
if (-not $javaHome -or -not (Test-Path (Join-Path $javaHome 'bin\javac.exe'))) {
    Write-Host 'A Java 21 JDK is required. Install Java 21, then run START_LOCAL.bat again.' -ForegroundColor Red
    exit 1
}
if (-not $mavenCommand -or -not (Test-Path $mavenCommand)) {
    Write-Host 'Maven is required. Install Maven 3.6.3 or later, then run START_LOCAL.bat again.' -ForegroundColor Red
    exit 1
}

$env:JAVA_HOME = $javaHome
$env:PATH = "$(Join-Path $javaHome 'bin');$(Split-Path -Parent $mavenCommand);$env:PATH"
$env:DEMO_MODE = 'true'
$env:SERVER_ADDRESS = '127.0.0.1'
$localRepository = Join-Path $projectRoot 'target\m2-repository'
Write-Host 'Building Study Companion. The first start may take a few minutes to download dependencies.'
Push-Location $projectRoot
try {
    & $mavenCommand -B "-Dmaven.repo.local=$localRepository" -DskipTests package
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally { Pop-Location }

$jar = Join-Path $projectRoot 'target\study-companion-0.1.0-SNAPSHOT.jar'
$logFile = Join-Path $projectRoot 'target\study-companion.log'
$errorFile = Join-Path $projectRoot 'target\study-companion-error.log'
$appProcess = Start-Process -FilePath (Join-Path $javaHome 'bin\java.exe') `
    -ArgumentList @('-jar', $jar) -WorkingDirectory $projectRoot -WindowStyle Hidden `
    -RedirectStandardOutput $logFile -RedirectStandardError $errorFile -PassThru
Set-Content -LiteralPath $pidFile -Value $appProcess.Id

for ($attempt = 0; $attempt -lt 45; $attempt++) {
    Start-Sleep -Seconds 1
    try {
        $health = Invoke-RestMethod -Uri "$url/health" -TimeoutSec 2 -ErrorAction Stop
        if ($health.status -eq 'ok') {
            Start-Process $url
            Write-Host "Study Companion is ready at $url"
            Write-Host 'Use STOP_LOCAL.bat to stop the local server.'
            exit 0
        }
    } catch { }
    if ($appProcess.HasExited) { break }
}

Write-Host 'The app did not start. Check target\study-companion-error.log for details.' -ForegroundColor Red
exit 1
