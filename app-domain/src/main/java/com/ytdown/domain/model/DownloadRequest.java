package com.ytdown.domain.model;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Pedido de download. Imutavel, construido via {@link Builder}.
 */
public final class DownloadRequest {

    private final String url;
    private final MediaType mediaType;
    private final VideoQuality videoQuality;
    private final AudioFormat audioFormat;
    private final int audioBitrateKbps;
    private final Path outputDirectory;
    private final boolean includeThumbnail;
    private final boolean embedMetadata;
    private final boolean downloadPlaylist;
    private final int playlistLimit;
    private final List<Integer> playlistItemIndexes;

    public DownloadRequest(String url,
                           MediaType mediaType,
                           VideoQuality videoQuality,
                           AudioFormat audioFormat,
                           int audioBitrateKbps,
                           Path outputDirectory,
                           boolean includeThumbnail,
                           boolean embedMetadata,
                           boolean downloadPlaylist,
                           int playlistLimit,
                           List<Integer> playlistItemIndexes) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("Informe a URL do video ou da playlist");
        }
        Objects.requireNonNull(mediaType, "mediaType");
        if (outputDirectory == null) {
            throw new IllegalArgumentException("Informe a pasta de destino");
        }
        this.url = url.trim();
        this.mediaType = mediaType;
        this.videoQuality = videoQuality == null ? VideoQuality.BEST : videoQuality;
        this.audioFormat = audioFormat == null ? AudioFormat.MP3 : audioFormat;
        this.audioBitrateKbps = audioBitrateKbps <= 0 ? 192 : audioBitrateKbps;
        this.outputDirectory = outputDirectory;
        this.includeThumbnail = includeThumbnail;
        this.embedMetadata = embedMetadata;
        this.downloadPlaylist = downloadPlaylist;
        this.playlistLimit = Math.max(playlistLimit, 0);
        if (playlistItemIndexes == null || playlistItemIndexes.isEmpty()) {
            this.playlistItemIndexes = Collections.<Integer>emptyList();
        } else {
            List<Integer> cleaned = new ArrayList<Integer>();
            for (Integer value : playlistItemIndexes) {
                if (value != null && value.intValue() > 0 && !cleaned.contains(value)) {
                    cleaned.add(value);
                }
            }
            Collections.sort(cleaned);
            this.playlistItemIndexes = Collections.unmodifiableList(cleaned);
        }
    }

    public boolean isAudioOnly() {
        return mediaType == MediaType.AUDIO;
    }

    public static Builder builder(String url) {
        return new Builder(url);
    }

    public String url() { return url; }
    public MediaType mediaType() { return mediaType; }
    public VideoQuality videoQuality() { return videoQuality; }
    public AudioFormat audioFormat() { return audioFormat; }
    public int audioBitrateKbps() { return audioBitrateKbps; }
    public Path outputDirectory() { return outputDirectory; }
    public boolean includeThumbnail() { return includeThumbnail; }
    public boolean embedMetadata() { return embedMetadata; }
    public boolean downloadPlaylist() { return downloadPlaylist; }
    public int playlistLimit() { return playlistLimit; }
    public List<Integer> playlistItemIndexes() { return playlistItemIndexes; }

    public static final class Builder {

        private final String url;
        private MediaType mediaType = MediaType.VIDEO;
        private VideoQuality videoQuality = VideoQuality.BEST;
        private AudioFormat audioFormat = AudioFormat.MP3;
        private int audioBitrateKbps = 192;
        private Path outputDirectory;
        private boolean includeThumbnail = true;
        private boolean embedMetadata = true;
        private boolean downloadPlaylist;
        private int playlistLimit;
        private List<Integer> playlistItemIndexes = Collections.<Integer>emptyList();

        private Builder(String url) {
            this.url = url;
        }

        public Builder mediaType(MediaType value) { this.mediaType = value; return this; }
        public Builder videoQuality(VideoQuality value) { this.videoQuality = value; return this; }
        public Builder audioFormat(AudioFormat value) { this.audioFormat = value; return this; }
        public Builder audioBitrateKbps(int value) { this.audioBitrateKbps = value; return this; }
        public Builder outputDirectory(Path value) { this.outputDirectory = value; return this; }
        public Builder includeThumbnail(boolean value) { this.includeThumbnail = value; return this; }
        public Builder embedMetadata(boolean value) { this.embedMetadata = value; return this; }
        public Builder downloadPlaylist(boolean value) { this.downloadPlaylist = value; return this; }
        public Builder playlistLimit(int value) { this.playlistLimit = value; return this; }

        public Builder playlistItemIndexes(List<Integer> value) {
            this.playlistItemIndexes = value == null ? Collections.<Integer>emptyList() : new ArrayList<Integer>(value);
            return this;
        }

        public DownloadRequest build() {
            return new DownloadRequest(url, mediaType, videoQuality, audioFormat, audioBitrateKbps,
                    outputDirectory, includeThumbnail, embedMetadata, downloadPlaylist, playlistLimit, playlistItemIndexes);
        }
    }
}
