package com.ytdown.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Metadados de uma playlist.
 */
public final class PlaylistMetadata {

    private final String id;
    private final String title;
    private final String uploader;
    private final List<VideoMetadata> items;

    public PlaylistMetadata(String id, String title, String uploader, List<VideoMetadata> items) {
        this.id = id;
        this.title = title == null || title.trim().isEmpty() ? "Playlist sem titulo" : title.trim();
        this.uploader = uploader == null || uploader.trim().isEmpty() ? "Desconhecido" : uploader.trim();
        this.items = items == null ? Collections.<VideoMetadata>emptyList()
                : Collections.unmodifiableList(new ArrayList<VideoMetadata>(items));
    }

    public int itemCount() { return items.size(); }
    public boolean isEmpty() { return items.isEmpty(); }

    public String id() { return id; }
    public String title() { return title; }
    public String uploader() { return uploader; }
    public List<VideoMetadata> items() { return items; }
}
