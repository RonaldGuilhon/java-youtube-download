package com.ytdown.domain.model;

import java.util.List;

/**
 * Metadados de uma playlist (ou de um video tratado como lista de um unico item).
 *
 * @param id       identificador da playlist
 * @param title    titulo
 * @param uploader canal/dono
 * @param items    itens da playlist (pode vir limitada pelo numero maximo configurado)
 */
public record PlaylistMetadata(String id, String title, String uploader, List<VideoMetadata> items) {

    public PlaylistMetadata {
        title = title == null || title.isBlank() ? "Playlist sem titulo" : title.trim();
        uploader = uploader == null || uploader.isBlank() ? "Desconhecido" : uploader.trim();
        items = items == null ? List.of() : List.copyOf(items);
    }

    public int itemCount() {
        return items.size();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }
}
