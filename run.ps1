$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$java = Join-Path $projectRoot '.tools\jdk-17.0.21.1+2\bin\java.exe'
$jar = Join-Path $projectRoot 'target\sn-app-1.0-SNAPSHOT-microbundle.jar'
$port = if ($env:PORT) { $env:PORT } else { '5000' }

if (-not (Test-Path $jar)) {
  & (Join-Path $projectRoot 'build.ps1')
}

& $java -jar $jar --port $port --nocluster
