# YouTube Downloader

Aplicativo desktop em **Java + JavaFX** para baixar vídeos/áudios do YouTube (via `yt-dlp`) e reproduzir a biblioteca local em um player estilo streaming.

## Funcionalidades

- Análise de URL (vídeo ou playlist) com metadados antes do download.
- Download de vídeo (qualidade selecionável) ou somente áudio (`mp3`, `m4a`, `opus`, `wav`).
- Progresso em tempo real, log e cancelamento.
- Biblioteca local persistida em SQLite (com importação de pastas).
- Player com fila, próxima/anterior, aleatório, repetição, seek e volume.
- Playlists criadas pelo usuário.

## Arquitetura

Projeto Maven multi-módulo:

- `app-domain` — modelos, portas e regras de domínio (sem JavaFX/frameworks).
- `app-infrastructure` — integrações externas: `yt-dlp`/`ffmpeg`, SQLite, varredura de arquivos.
- `app-desktop` — interface JavaFX.

## Requisitos

- Windows (scripts atuais em PowerShell).
- Docker Desktop (para compilar, pois o host pode não ter JDK 21/Maven configurados).
- Conexão com internet no bootstrap (baixa JDK 21 portátil, `yt-dlp` e `ffmpeg`).

> O app usa `yt-dlp` e `ffmpeg` externos. O `bootstrap` baixa versões portáteis para `.tools/`.

## Como executar (Windows)

1. Baixar ferramentas portáteis (JDK 21 + yt-dlp + ffmpeg):

   ```powershell
   .\scripts\bootstrap.ps1
   ```

2. Compilar (via Docker):

   ```powershell
   .\scripts\build.ps1
   ```

3. Executar:

   ```powershell
   .\scripts\run.ps1
   ```

## Scripts

- `scripts/bootstrap.ps1` — baixa JDK 21 (Temurin), `yt-dlp.exe` e `ffmpeg` para `.tools/`.
- `scripts/build.ps1` — compila com `maven:3.9-eclipse-temurin-21` via Docker. Use `-SkipTests` se necessário.
- `scripts/run.ps1` — inicia o app com o JDK 21 portátil e o classpath de `app-desktop/target`.

## Dados locais

- Banco/configuração: `.data/` (ou `~/.ytdown` quando `ytdown.data.dir` não é definido).
- Destino padrão dos downloads: `~/Downloads/YouTube`.

## Observações

- O download depende da disponibilidade do `yt-dlp` e do acesso ao conteúdo.
- Para conversão/merge/metadados/miniaturas, o `ffmpeg` deve estar disponível.
- Respeite os termos das plataformas e os direitos autorais do conteúdo baixado.
