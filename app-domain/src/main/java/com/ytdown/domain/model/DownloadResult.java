package com.ytdown.domain.model;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;

/**
 * Resultado do download de um item.
 */
public final class DownloadResult {

    private final String videoId;
    private final String title;
    private final MediaType mediaType;
    private final Path filePath;
    private final Path artworkPath;
    private final Duration duration;
    private final boolean success;
    private final String errorMessage;

    public DownloadResult(String videoId,
                          String title,
                          MediaType mediaType,
                          Path filePath,
                          Path artworkPath,
                          Duration duration,
                          boolean success,
                          String errorMessage) {
        this.videoId = videoId;
        this.title = title == null || title.trim().isEmpty() ? "Sem titulo" : title;
        this.mediaType = mediaType;
        this.filePath = filePath;
        this.artworkPath = artworkPath;
        this.duration = duration == null ? Duration.ZERO : duration;
        this.success = success;
        this.errorMessage = errorMessage == null ? "" : errorMessage;
    }

    public static DownloadResult success(String videoId, String title, MediaType mediaType, Path filePath) {
        return new DownloadResult(videoId, title, mediaType, filePath, null, Duration.ZERO, true, "");
    }

    public static DownloadResult failure(String title, MediaType mediaType, String errorMessage) {
        return new DownloadResult("", title, mediaType, null, null, Duration.ZERO, false, errorMessage);
    }

    public Optional<Path> file() {
        return Optional.ofNullable(filePath);
    }

    public DownloadResult withArtwork(Path artwork) {
        return new DownloadResult(videoId, title, mediaType, filePath, artwork, duration, success, errorMessage);
    }

    public DownloadResult withDuration(Duration value) {
        return new DownloadResult(videoId, title, mediaType, filePath, artworkPath, value, success, errorMessage);
    }

    public String videoId() { return videoId; }
    public String title() { return title; }
    public MediaType mediaType() { return mediaType; }
    public Path filePath() { return filePath; }
    public Path artworkPath() { return artworkPath; }
    public Duration duration() { return duration; }
    public boolean success() { return success; }
    public String errorMessage() { return errorMessage; }
}
