$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$jarName = 'sn-app-1.0-SNAPSHOT.jar'

try {
  $running = Get-CimInstance Win32_Process -Filter "Name='java.exe'" -ErrorAction Stop |
    Where-Object { $_.CommandLine -like "*$jarName*" }
  foreach ($proc in $running) {
    Stop-Process -Id $proc.ProcessId -Force
  }
  if ($running) {
    Start-Sleep -Milliseconds 300
  }
} catch {
  # Ignore if process inspection is unavailable; build.ps1 will report any file lock.
}

& (Join-Path $projectRoot 'build.ps1')
if ($LASTEXITCODE -ne 0) {
  exit $LASTEXITCODE
}

& (Join-Path $projectRoot 'run.ps1')
