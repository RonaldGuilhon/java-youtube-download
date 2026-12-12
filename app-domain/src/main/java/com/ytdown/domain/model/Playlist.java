package com.ytdown.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Playlist criada pelo usuario dentro do aplicativo.
 */
public final class Playlist {

    /** Identificador de uma playlist que ainda nao foi persistida. */
    public static final long NEW = 0L;

    private final long id;
    private final String name;
    private final Instant createdAt;
    private final List<Long> trackIds;

    public Playlist(long id, String name, Instant createdAt, List<Long> trackIds) {
        this.id = id;
        this.name = name == null || name.trim().isEmpty() ? "Nova playlist" : name.trim();
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        this.trackIds = trackIds == null ? Collections.<Long>emptyList()
                : Collections.unmodifiableList(new ArrayList<Long>(trackIds));
    }

    public static Playlist empty(String name) {
        return new Playlist(NEW, name, Instant.now(), Collections.<Long>emptyList());
    }

    public boolean isPersisted() { return id > NEW; }
    public int size() { return trackIds.size(); }
    public String sizeLabel() { return trackIds.size() == 1 ? "1 faixa" : trackIds.size() + " faixas"; }

    public long id() { return id; }
    public String name() { return name; }
    public Instant createdAt() { return createdAt; }
    public List<Long> trackIds() { return trackIds; }
}
