package com.ytdown.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Playlist criada pelo usuario dentro do aplicativo.
 *
 * @param id        chave primaria; use {@link #NEW} para playlists ainda nao persistidas
 * @param name      nome da playlist
 * @param createdAt data de criacao
 * @param trackIds  ids das faixas, na ordem de reproducao
 */
public record Playlist(long id, String name, Instant createdAt, List<Long> trackIds) {

    /** Identificador de uma playlist que ainda nao foi persistida. */
    public static final long NEW = 0L;

    public Playlist {
        name = name == null || name.isBlank() ? "Nova playlist" : name.trim();
        createdAt = createdAt == null ? Instant.now() : createdAt;
        trackIds = trackIds == null ? List.of() : List.copyOf(trackIds);
    }

    public static Playlist empty(String name) {
        return new Playlist(NEW, name, Instant.now(), List.of());
    }

    public boolean isPersisted() {
        return id > NEW;
    }

    public int size() {
        return trackIds.size();
    }

    public String sizeLabel() {
        return trackIds.size() == 1 ? "1 faixa" : trackIds.size() + " faixas";
    }
}
