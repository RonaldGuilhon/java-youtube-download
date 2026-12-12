<#
    run.ps1
    Executa o aplicativo JavaFX usando o JDK 21 portatil (.tools/jdk21) e as
    dependencias geradas pelo build Docker (app-desktop/target/lib).
#>
[CmdletBinding()]
param(
    [string]$ToolsDir
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

$javaExe = Join-Path $root '.tools\jdk21\bin\java.exe'
if (-not (Test-Path $javaExe)) {
    Write-Host 'JDK 21 portatil nao encontrado. Execute primeiro: .\scripts\bootstrap.ps1' -ForegroundColor Red
    exit 1
}

$classes = Join-Path $root 'app-desktop\target\classes'
$libDir  = Join-Path $root 'app-desktop\target\lib'
if (-not (Test-Path $classes)) {
    Write-Host 'Build nao encontrado. Execute primeiro: .\scripts\build.ps1' -ForegroundColor Red
    exit 1
}

if (-not $ToolsDir) { $ToolsDir = Join-Path $root '.tools\bin' }
if (-not (Test-Path (Join-Path $ToolsDir 'yt-dlp.exe'))) {
    Write-Host "Aviso: yt-dlp.exe nao encontrado em $ToolsDir. Rode .\scripts\bootstrap.ps1" -ForegroundColor Yellow
}

$classpath = "$classes;$libDir\*"

Write-Host '==> Iniciando YouTube Downloader' -ForegroundColor Cyan
& $javaExe `
    '-Dfile.encoding=UTF-8' `
    "-Dytdown.tools.dir=$ToolsDir" `
    "-Dytdown.data.dir=$root\.data" `
    '-cp' $classpath `
    'com.ytdown.desktop.Launcher'

exit $LASTEXITCODE
