<#
    build.ps1
    Compila o projeto usando Docker (JDK 21 + Maven) e publica o resultado em
    app-desktop/target (classes + dependencias em app-desktop/target/lib).
#>
[CmdletBinding()]
param(
    [switch]$SkipTests
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

Push-Location $root
try {
    Write-Host '==> Compilando via Docker (maven 3.9 + temurin 21)' -ForegroundColor Cyan

    $mvnArgs = 'mvn -B clean package -Djavafx.classifier=win'
    if ($SkipTests) { $mvnArgs += ' -DskipTests' }

    docker compose build build
    if ($LASTEXITCODE -ne 0) {
        Write-Host '==> Falha ao construir a imagem Docker' -ForegroundColor Red
        exit $LASTEXITCODE
    }

    docker compose run --rm build sh -c "$mvnArgs"
    $exit = $LASTEXITCODE

    if ($exit -ne 0) {
        Write-Host "==> Falha no build (exit $exit)" -ForegroundColor Red
        exit $exit
    }

    Write-Host ''
    Write-Host '==> Build concluido' -ForegroundColor Green
    Write-Host '    Execute: .\scripts\run.ps1' -ForegroundColor Green
}
finally {
    Pop-Location
}
