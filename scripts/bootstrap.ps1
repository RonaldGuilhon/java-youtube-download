<#
    bootstrap.ps1
    Baixa as ferramentas externas usadas pelo app:
      * yt-dlp   -> .tools/bin/yt-dlp.exe
      * ffmpeg   -> .tools/bin/ffmpeg.exe / ffprobe.exe

    Requisitos locais: Java 8 (JDK 8 com JavaFX) e Maven para compilar/executar.
    O script e idempotente: o que ja existe e ignorado.
#>
[CmdletBinding()]
param(
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$root     = Split-Path -Parent $PSScriptRoot
$toolsDir = Join-Path $root '.tools'
$binDir   = Join-Path $toolsDir 'bin'

New-Item -ItemType Directory -Force -Path $toolsDir, $binDir | Out-Null

function Write-Step {
    param([string]$Message)
    Write-Host ''
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Get-File {
    param([string]$Url, [string]$Destination)
    if ((Test-Path $Destination) -and -not $Force) {
        Write-Host "    ja existe: $(Split-Path -Leaf $Destination)" -ForegroundColor DarkGray
        return
    }
    Write-Host "    baixando $(Split-Path -Leaf $Destination) ..." -ForegroundColor DarkGray
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -Uri $Url -OutFile $Destination -UseBasicParsing
}

# ---------------------------------------------------------------- yt-dlp ----
Write-Step 'yt-dlp'
Get-File -Url 'https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe' `
         -Destination (Join-Path $binDir 'yt-dlp.exe')

# ---------------------------------------------------------------- ffmpeg ----
Write-Step 'ffmpeg'
$ffmpegExe = Join-Path $binDir 'ffmpeg.exe'
if ((Test-Path $ffmpegExe) -and -not $Force) {
    Write-Host '    ja instalado em .tools\bin' -ForegroundColor DarkGray
} else {
    $ffZip = Join-Path $toolsDir 'ffmpeg.zip'
    Get-File -Url 'https://www.gyan.dev/ffmpeg/builds/ffmpeg-release-essentials.zip' -Destination $ffZip

    $tmp = Join-Path $toolsDir 'ffmpeg-tmp'
    if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
    Expand-Archive -Path $ffZip -DestinationPath $tmp -Force
    $ffBin = Get-ChildItem $tmp -Recurse -Directory -Filter 'bin' | Select-Object -First 1
    Copy-Item (Join-Path $ffBin.FullName '*') $binDir -Force
    Remove-Item $tmp -Recurse -Force
    Remove-Item $ffZip -Force
    Write-Host '    ffmpeg instalado em .tools\bin' -ForegroundColor Green
}

Write-Step 'Concluido'
Write-Host "    Ferramentas em: $binDir" -ForegroundColor Green
Write-Host '    Proximo passo: .\scripts\build.ps1' -ForegroundColor Green
