param([switch]$SkipTests)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root

try {
    $mvn = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if (-not $mvn) { $mvn = Get-Command mvn -ErrorAction SilentlyContinue }

    if (-not $mvn) {
        $netbeansMvn = "C:\Program Files\NetBeans-12.6\netbeans\java\maven\bin\mvn.cmd"
        if (Test-Path $netbeansMvn) { $mvn = $netbeansMvn }
    }
    if (-not $mvn) { throw "Maven nao encontrado no PATH." }

    $javaHome = $env:JAVA_HOME
    if (-not $javaHome -and (Test-Path "C:\Program Files\Java\jdk1.8.0_491")) {
        $javaHome = "C:\Program Files\Java\jdk1.8.0_491"
    }
    if ($javaHome) { $env:JAVA_HOME = $javaHome }

    Write-Host "==> Compilando (Java 8 / Maven)" -ForegroundColor Cyan
    if ($javaHome) { Write-Host "    JAVA_HOME=$javaHome" -ForegroundColor DarkGray }

    $args = @("-Dfile.encoding=UTF-8", "clean", "package")
    if ($SkipTests) { $args += "-DskipTests" }

    & $mvn @args
    $exit = $LASTEXITCODE
    if ($exit -ne 0) {
        Write-Host "==> Falha no build (exit $exit)" -ForegroundColor Red
        exit $exit
    }

    $jar = Join-Path $root "app-desktop\target\ytdown-desktop.jar"
    if (Test-Path $jar) {
        Write-Host "==> Build concluido: $jar" -ForegroundColor Green
    } else {
        Write-Host "==> Build concluido." -ForegroundColor Green
    }
}
finally {
    Pop-Location
}
