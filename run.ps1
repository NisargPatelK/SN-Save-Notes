$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$java = Join-Path $projectRoot '.tools\jdk-17.0.21.1+2\bin\java.exe'
$jar = Join-Path $projectRoot 'target\simple-site-0.0.1-SNAPSHOT.jar'

if (-not (Test-Path $jar)) {
  & (Join-Path $projectRoot 'build.ps1')
}

& $java -jar $jar
