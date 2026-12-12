package com.ytdown.domain.model;

import com.ytdown.domain.util.TimeText;

import java.time.Duration;

/**
 * Metadados de um video individual, obtidos via yt-dlp antes do download.
 *
 * @param id           identificador do video no YouTube
 * @param title        titulo
 * @param uploader     canal/autor
 * @param webpageUrl   url original
 * @param duration     duracao (pode ser {@link Duration#ZERO} quando desconhecida)
 * @param thumbnailUrl url da miniatura
 * @param viewCount    numero de visualizacoes (0 quando desconhecido)
 */
public record VideoMetadata(
        String id,
        String title,
        String uploader,
        String webpageUrl,
        Duration duration,
        String thumbnailUrl,
        long viewCount
) {

    public VideoMetadata {
        title = title == null || title.isBlank() ? "Sem titulo" : title.trim();
        uploader = uploader == null || uploader.isBlank() ? "Desconhecido" : uploader.trim();
        duration = duration == null ? Duration.ZERO : duration;
        thumbnailUrl = thumbnailUrl == null ? "" : thumbnailUrl;
    }

    public String formattedDuration() {
        return TimeText.format(duration);
    }

    public String formattedViews() {
        if (viewCount <= 0) {
            return "";
        }
        if (viewCount >= 1_000_000_000L) {
            return String.format("%.1f bi de visualizacoes", viewCount / 1_000_000_000d);
        }
        if (viewCount >= 1_000_000L) {
            return String.format("%.1f mi de visualizacoes", viewCount / 1_000_000d);
        }
        if (viewCount >= 1_000L) {
            return String.format("%.1f mil de visualizacoes", viewCount / 1_000d);
        }
        return viewCount + " visualizacoes";
    }
}
