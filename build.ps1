$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$env:JAVA_HOME = Join-Path $projectRoot '.tools\jdk-17.0.21.1+2'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

& (Join-Path $projectRoot '.tools\apache-maven-3.9.9\bin\mvn.cmd') `
  -s (Join-Path $projectRoot 'maven-settings.xml') `
  -DskipTests clean package
