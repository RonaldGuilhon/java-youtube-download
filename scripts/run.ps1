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

if (-not $ToolsDir) { $ToolsDir = Join-Path $root ".tools\bin" }

$classes = Join-Path $root "app-desktop\target\classes"
$libDir  = Join-Path $root "app-desktop\target\lib"

if (-not (Test-Path $classes)) {
    Write-Host "==> Projeto nao compilado. Rode .\scripts\build.ps1 antes." -ForegroundColor Red
    exit 1
}

if (-not (Test-Path (Join-Path $ToolsDir "yt-dlp.exe"))) {
    Write-Host "Aviso: yt-dlp.exe nao encontrado em $ToolsDir. Rode .\scripts\bootstrap.ps1" -ForegroundColor Yellow
}

$classpath = "$classes;$libDir\*"

Write-Host "==> Iniciando YouTube Downloader" -ForegroundColor Cyan
& $javaExe `
    "-Dfile.encoding=UTF-8" `
    "-Dytdown.tools.dir=$ToolsDir" `
    "-Dytdown.data.dir=$root\.data" `
    -cp $classpath `
    com.ytdown.desktop.Launcher

exit $LASTEXITCODE
