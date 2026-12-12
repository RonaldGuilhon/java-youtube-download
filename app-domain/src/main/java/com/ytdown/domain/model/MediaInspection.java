package com.ytdown.domain.model;

/**
 * Resultado da inspecao de uma URL: ou e um video unico, ou uma playlist.
 * Exatamente um dos campos e preenchido.
 */
public final class MediaInspection {

    private final VideoMetadata video;
    private final PlaylistMetadata playlist;

    public MediaInspection(VideoMetadata video, PlaylistMetadata playlist) {
        if (video == null && playlist == null) {
            throw new IllegalArgumentException("A inspecao precisa conter um video ou uma playlist");
        }
        this.video = video;
        this.playlist = playlist;
    }

    public static MediaInspection ofVideo(VideoMetadata video) {
        return new MediaInspection(video, null);
    }

    public static MediaInspection ofPlaylist(PlaylistMetadata playlist) {
        return new MediaInspection(null, playlist);
    }

    public boolean isPlaylist() { return playlist != null; }

    /** Titulo a ser exibido, seja video ou playlist. */
    public String displayTitle() {
        return isPlaylist() ? playlist.title() : video.title();
    }

    public VideoMetadata video() { return video; }
    public PlaylistMetadata playlist() { return playlist; }
}
