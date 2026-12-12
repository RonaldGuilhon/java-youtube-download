param([string]$ToolsDir)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

$javaExe = $null
if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\java.exe"))) {
    $javaExe = Join-Path $env:JAVA_HOME "bin\java.exe"
} elseif (Test-Path "C:\Program Files\Java\jdk1.8.0_491\bin\java.exe") {
    $javaExe = "C:\Program Files\Java\jdk1.8.0_491\bin\java.exe"
} else {
    $cmd = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($cmd) { $javaExe = $cmd.Source }
}
if (-not $javaExe) { throw "Java nao encontrado. Configure JAVA_HOME (Java 8+)." }

$jar = Join-Path $root "app-desktop\target\ytdown-desktop.jar"
if (-not (Test-Path $jar)) {
    Write-Host "JAR nao encontrado. Execute: .\scripts\build.ps1" -ForegroundColor Red
    exit 1
}
if (-not $ToolsDir) { $ToolsDir = Join-Path $root ".tools\bin" }

Write-Host "==> Iniciando YouTube Downloader (JAR)" -ForegroundColor Cyan
& $javaExe "-Dfile.encoding=UTF-8" "-Dytdown.tools.dir=$ToolsDir" "-Dytdown.data.dir=$root\.data" -jar $jar
exit $LASTEXITCODE
