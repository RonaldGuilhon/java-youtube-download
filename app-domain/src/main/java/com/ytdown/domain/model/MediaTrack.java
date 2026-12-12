package com.ytdown.domain.model;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Faixa da biblioteca local (arquivo ja baixado ou importado).
 */
public final class MediaTrack {

    /** Identificador de um registro que ainda nao foi persistido. */
    public static final long NEW = 0L;

    private final long id;
    private final String title;
    private final String artist;
    private final Path filePath;
    private final Path artworkPath;
    private final Duration duration;
    private final MediaType mediaType;
    private final Instant addedAt;

    public MediaTrack(long id,
                      String title,
                      String artist,
                      Path filePath,
                      Path artworkPath,
                      Duration duration,
                      MediaType mediaType,
                      Instant addedAt) {
        this.id = id;
        this.title = title == null || title.trim().isEmpty() ? "Sem titulo" : title.trim();
        this.artist = artist == null || artist.trim().isEmpty() ? "Desconhecido" : artist.trim();
        this.filePath = filePath;
        this.artworkPath = artworkPath;
        this.duration = duration == null ? Duration.ZERO : duration;
        this.mediaType = mediaType;
        this.addedAt = addedAt == null ? Instant.now() : addedAt;
    }

    public boolean isPersisted() { return id > NEW; }

    public MediaTrack withId(long newId) {
        return new MediaTrack(newId, title, artist, filePath, artworkPath, duration, mediaType, addedAt);
    }

    public boolean hasArtwork() { return artworkPath != null; }

    public long id() { return id; }
    public String title() { return title; }
    public String artist() { return artist; }
    public Path filePath() { return filePath; }
    public Path artworkPath() { return artworkPath; }
    public Duration duration() { return duration; }
    public MediaType mediaType() { return mediaType; }
    public Instant addedAt() { return addedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MediaTrack)) return false;
        MediaTrack that = (MediaTrack) o;
        return id == that.id && Objects.equals(filePath, that.filePath);
    }

    @Override
    public int hashCode() { return Objects.hash(Long.valueOf(id), filePath); }
}
