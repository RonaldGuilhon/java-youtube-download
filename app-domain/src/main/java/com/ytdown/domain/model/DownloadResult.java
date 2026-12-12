package com.ytdown.domain.model;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Resultado do download de um item.
 *
 * @param videoId      identificador do video (pode ser vazio)
 * @param title        titulo do item
 * @param mediaType    tipo de midia gerado
 * @param filePath     arquivo gerado (nulo em caso de falha)
 * @param artworkPath  capa gerada ao lado do arquivo (nulo quando nao aplicavel)
 * @param duration     duracao conhecida (ZERO quando desconhecida)
 * @param success      true quando o arquivo foi gerado
 * @param errorMessage detalhe do erro quando {@code success == false}
 */
public record DownloadResult(
        String videoId,
        String title,
        MediaType mediaType,
        Path filePath,
        Path artworkPath,
        java.time.Duration duration,
        boolean success,
        String errorMessage
) {

    public DownloadResult {
        title = title == null || title.isBlank() ? "Sem titulo" : title;
        duration = duration == null ? java.time.Duration.ZERO : duration;
        errorMessage = errorMessage == null ? "" : errorMessage;
    }

    public static DownloadResult success(String videoId, String title, MediaType mediaType, Path filePath) {
        return new DownloadResult(videoId, title, mediaType, filePath, null, java.time.Duration.ZERO, true, "");
    }

    public static DownloadResult failure(String title, MediaType mediaType, String errorMessage) {
        return new DownloadResult("", title, mediaType, null, null, java.time.Duration.ZERO, false, errorMessage);
    }

    public Optional<Path> file() {
        return Optional.ofNullable(filePath);
    }

    public DownloadResult withArtwork(Path artwork) {
        return new DownloadResult(videoId, title, mediaType, filePath, artwork, duration, success, errorMessage);
    }

    public DownloadResult withDuration(java.time.Duration value) {
        return new DownloadResult(videoId, title, mediaType, filePath, artworkPath, value, success, errorMessage);
    }
}
