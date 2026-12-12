<#
    bootstrap.ps1
    Baixa e prepara as ferramentas portateis usadas pelo app fora do Docker:
      * Temurin JDK 21  -> .tools/jdk21            (a maquina host so possui o JDK 1.8)
      * yt-dlp          -> .tools/bin/yt-dlp.exe   (motor de download)
      * ffmpeg/ffprobe  -> .tools/bin/ffmpeg.exe   (conversao de audio / merge de video)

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
$jdkDir   = Join-Path $toolsDir 'jdk21'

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

# ---------------------------------------------------------------- JDK 21 ----
Write-Step 'JDK 21 (Temurin)'
$javaExe = Join-Path $jdkDir 'bin\java.exe'
if ((Test-Path $javaExe) -and -not $Force) {
    Write-Host '    ja instalado em .tools\jdk21' -ForegroundColor DarkGray
} else {
    $jdkZip = Join-Path $toolsDir 'jdk21.zip'
    $jdkUrl = 'https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse?project=jdk'
    Get-File -Url $jdkUrl -Destination $jdkZip

    $tmp = Join-Path $toolsDir 'jdk21-tmp'
    if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
    Expand-Archive -Path $jdkZip -DestinationPath $tmp -Force
    $inner = Get-ChildItem $tmp -Directory | Select-Object -First 1
    if (Test-Path $jdkDir) { Remove-Item $jdkDir -Recurse -Force }
    Move-Item $inner.FullName $jdkDir
    Remove-Item $tmp -Recurse -Force
    Remove-Item $jdkZip -Force
    Write-Host '    JDK 21 instalado em .tools\jdk21' -ForegroundColor Green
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
Write-Host "    Ferramentas em: $toolsDir" -ForegroundColor Green
Write-Host '    Proximo passo: .\scripts\build.ps1' -ForegroundColor Green
