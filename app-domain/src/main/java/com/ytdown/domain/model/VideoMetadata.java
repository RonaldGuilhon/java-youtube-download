package com.ytdown.domain.model;

import com.ytdown.domain.util.TimeText;
import java.time.Duration;

/**
 * Metadados de um video individual, obtidos via yt-dlp antes do download.
 */
public final class VideoMetadata {

    private final String id;
    private final String title;
    private final String uploader;
    private final String webpageUrl;
    private final Duration duration;
    private final String thumbnailUrl;
    private final long viewCount;

    public VideoMetadata(String id,
                         String title,
                         String uploader,
                         String webpageUrl,
                         Duration duration,
                         String thumbnailUrl,
                         long viewCount) {
        this.id = id;
        this.title = title == null || title.trim().isEmpty() ? "Sem titulo" : title.trim();
        this.uploader = uploader == null || uploader.trim().isEmpty() ? "Desconhecido" : uploader.trim();
        this.webpageUrl = webpageUrl;
        this.duration = duration == null ? Duration.ZERO : duration;
        this.thumbnailUrl = thumbnailUrl == null ? "" : thumbnailUrl;
        this.viewCount = viewCount;
    }

    public String formattedDuration() { return TimeText.format(duration); }

    public String formattedViews() {
        if (viewCount <= 0) {
            return "";
        }
        if (viewCount >= 1000000000L) {
            return String.format("%.1f bi de visualizacoes", viewCount / 1000000000d);
        }
        if (viewCount >= 1000000L) {
            return String.format("%.1f mi de visualizacoes", viewCount / 1000000d);
        }
        if (viewCount >= 1000L) {
            return String.format("%.1f mil de visualizacoes", viewCount / 1000d);
        }
        return viewCount + " visualizacoes";
    }

    public String id() { return id; }
    public String title() { return title; }
    public String uploader() { return uploader; }
    public String webpageUrl() { return webpageUrl; }
    public Duration duration() { return duration; }
    public String thumbnailUrl() { return thumbnailUrl; }
    public long viewCount() { return viewCount; }
}
