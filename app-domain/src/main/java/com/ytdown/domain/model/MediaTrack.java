package com.ytdown.domain.model;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

/**
 * Faixa da biblioteca local (arquivo ja baixado ou importado).
 *
 * @param id          chave primaria; use {@link #NEW} para registros ainda nao persistidos
 * @param title       titulo
 * @param artist      canal/autor
 * @param filePath    caminho do arquivo de midia
 * @param artworkPath caminho da capa (pode ser nulo)
 * @param duration    duracao (ZERO quando desconhecida)
 * @param mediaType   video ou audio
 * @param addedAt     instante em que entrou na biblioteca
 */
public record MediaTrack(
        long id,
        String title,
        String artist,
        Path filePath,
        Path artworkPath,
        Duration duration,
        MediaType mediaType,
        Instant addedAt
) {

    /** Identificador de um registro que ainda nao foi persistido. */
    public static final long NEW = 0L;

    public MediaTrack {
        title = title == null || title.isBlank() ? "Sem titulo" : title.trim();
        artist = artist == null || artist.isBlank() ? "Desconhecido" : artist.trim();
        duration = duration == null ? Duration.ZERO : duration;
        addedAt = addedAt == null ? Instant.now() : addedAt;
    }

    public boolean isPersisted() {
        return id > NEW;
    }

    public MediaTrack withId(long newId) {
        return new MediaTrack(newId, title, artist, filePath, artworkPath, duration, mediaType, addedAt);
    }

    public boolean hasArtwork() {
        return artworkPath != null;
    }
}
