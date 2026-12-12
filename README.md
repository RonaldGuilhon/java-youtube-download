# YouTube Downloader

Aplicativo desktop em **Java + JavaFX** para baixar vídeos/áudios do YouTube (via `yt-dlp`) e reproduzir a biblioteca local em um player estilo streaming.

## Funcionalidades

- Análise de URL (vídeo ou playlist) com metadados antes do download.
- Download de vídeo (qualidade selecionável) ou somente áudio (`mp3`, `m4a`, `opus`, `wav`).
- Seleção de itens da playlist (checkbox por item, todos marcados por padrão).
- Progresso em tempo real, log e cancelamento.
- Biblioteca local persistida em SQLite (importação de pastas e remoção de faixas).
- Player com fila, próxima/anterior, aleatório, repetição, seek e volume.
- Playlists criadas pelo usuário.

## Arquitetura

Projeto Maven multi-módulo:

- `app-domain` — modelos, portas e regras de domínio (sem JavaFX/frameworks).
- `app-infrastructure` — integrações externas: `yt-dlp`/`ffmpeg`, SQLite, varredura de arquivos.
- `app-desktop` — interface JavaFX.

## Requisitos

- Windows.
- **Java 8** (JDK 8 com JavaFX) para compilar/executar localmente.
- Maven (ou o Maven do NetBeans).
- Conexão com internet no bootstrap (baixa `yt-dlp` e `ffmpeg`).

> O app usa `yt-dlp` e `ffmpeg` externos. O `bootstrap` baixa versões portáteis para `.tools/`.

## Como executar (Windows)

1. Baixar ferramentas portáteis (`yt-dlp` + `ffmpeg`):

   ```powershell
   .\scripts\bootstrap.ps1
   ```

2. Compilar:

   ```powershell
   .\scripts\build.ps1
   ```

3. Executar:

   ```powershell
   .\scripts\run.ps1
   ```

## Gerar JAR (para o usuário executar)

Para gerar o JAR do app:

```powershell
.\scripts\package-jar.ps1
```

Saída:
- `app-desktop\target\ytdown-desktop.jar`
- Dependências em `app-desktop\target\lib\`

Como executar (Java 8):

```powershell
.\scripts\run-jar.ps1
```

Ou manualmente:

```powershell
java -cp "app-desktop\target\ytdown-desktop.jar;app-desktop\target\lib\*" com.ytdown.desktop.Launcher
```

> Observação: o projeto usa **Java 8**. O `Main-Class` do JAR está configurado, mas como as dependências ficam em `target/lib`, o uso recomendado é `run-jar.ps1` (ou o classpath acima).

## Scripts

- `scripts/bootstrap.ps1` — baixa `yt-dlp.exe` e `ffmpeg` para `.tools/`.
- `scripts/build.ps1` — compila com Maven usando Java 8 local. Use `-SkipTests` se necessário.
- `scripts/package-jar.ps1` — empacota o JAR (via build).
- `scripts/run.ps1` — inicia o app com o classpath de `app-desktop/target`.
- `scripts/run-jar.ps1` — inicia o app usando o JAR gerado.

## Dados locais

- Banco/configuração: `.data/` (ou `~/.ytdown` quando `ytdown.data.dir` não é definido).
- Destino padrão dos downloads: `~/Downloads/YouTube`.

## Observações

- O download depende da disponibilidade do `yt-dlp` e do acesso ao conteúdo.
- Para conversão/merge/metadados/miniaturas, o `ffmpeg` deve estar disponível.
- Respeite os termos das plataformas e os direitos autorais do conteúdo baixado.
