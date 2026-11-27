$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$pidFile = Join-Path $projectRoot 'target\study-companion.pid'
if (-not (Test-Path $pidFile)) {
    Write-Host 'No Study Companion process ID was found.'
    exit 0
}
$processId = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
$processInfo = Get-CimInstance Win32_Process -Filter "ProcessId = $processId" -ErrorAction SilentlyContinue
if ($processInfo -and $processInfo.Name -eq 'java.exe' -and $processInfo.CommandLine -like '*study-companion-0.1.0-SNAPSHOT.jar*') {
    Stop-Process -Id $processId -Force
    Write-Host 'Study Companion stopped.'
} else {
    Write-Host 'The saved process ID does not belong to Study Companion. No process was stopped.'
}
Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
