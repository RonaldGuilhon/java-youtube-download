package com.ytdown.domain.model;

/**
 * Resultado da inspecao de uma URL: ou e um video unico, ou uma playlist.
 * Exatamente um dos campos e preenchido.
 */
public record MediaInspection(VideoMetadata video, PlaylistMetadata playlist) {

    public MediaInspection {
        if (video == null && playlist == null) {
            throw new IllegalArgumentException("A inspecao precisa conter um video ou uma playlist");
        }
    }

    public static MediaInspection ofVideo(VideoMetadata video) {
        return new MediaInspection(video, null);
    }

    public static MediaInspection ofPlaylist(PlaylistMetadata playlist) {
        return new MediaInspection(null, playlist);
    }

    public boolean isPlaylist() {
        return playlist != null;
    }

    /** Titulo a ser exibido, seja video ou playlist. */
    public String displayTitle() {
        return isPlaylist() ? playlist.title() : video.title();
    }
}
