package com.ytdown.domain.model;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Pedido de download. Imutavel, construido via {@link Builder}.
 *
 * @param url              url do video ou da playlist
 * @param mediaType        video ou apenas audio
 * @param videoQuality     resolucao maxima (ignorada quando {@code mediaType == AUDIO})
 * @param audioFormat      formato de saida do audio (ignorado quando {@code mediaType == VIDEO})
 * @param audioBitrateKbps bitrate do audio em kbps
 * @param outputDirectory  pasta de destino
 * @param includeThumbnail baixar a miniatura (capa) junto com a midia
 * @param embedMetadata    gravar titulo/autor nos metadados do arquivo
 * @param downloadPlaylist    true para baixar itens da playlist da url
 * @param playlistLimit       numero maximo de itens da playlist (0 = sem limite)
 * @param playlistItemIndexes indices (1-based) dos itens da playlist a baixar; vazio = usar limite/todos
 */
public record DownloadRequest(
        String url,
        MediaType mediaType,
        VideoQuality videoQuality,
        AudioFormat audioFormat,
        int audioBitrateKbps,
        Path outputDirectory,
        boolean includeThumbnail,
        boolean embedMetadata,
        boolean downloadPlaylist,
        int playlistLimit,
        List<Integer> playlistItemIndexes
) {

    public DownloadRequest {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Informe a URL do video ou da playlist");
        }
        Objects.requireNonNull(mediaType, "mediaType");
        if (outputDirectory == null) {
            throw new IllegalArgumentException("Informe a pasta de destino");
        }
        videoQuality = videoQuality == null ? VideoQuality.BEST : videoQuality;
        audioFormat = audioFormat == null ? AudioFormat.MP3 : audioFormat;
        audioBitrateKbps = audioBitrateKbps <= 0 ? 192 : audioBitrateKbps;
        playlistLimit = Math.max(playlistLimit, 0);
        url = url.trim();
        if (playlistItemIndexes == null || playlistItemIndexes.isEmpty()) {
            playlistItemIndexes = List.of();
        } else {
            playlistItemIndexes = playlistItemIndexes.stream()
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .filter(i -> i > 0)
                    .distinct()
                    .sorted()
                    .boxed()
                    .toList();
        }
    }

    public boolean isAudioOnly() {
        return mediaType == MediaType.AUDIO;
    }

    public static Builder builder(String url) {
        return new Builder(url);
    }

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
        private List<Integer> playlistItemIndexes = List.of();

        private Builder(String url) {
            this.url = url;
        }

        public Builder mediaType(MediaType value) {
            this.mediaType = value;
            return this;
        }

        public Builder videoQuality(VideoQuality value) {
            this.videoQuality = value;
            return this;
        }

        public Builder audioFormat(AudioFormat value) {
            this.audioFormat = value;
            return this;
        }

        public Builder audioBitrateKbps(int value) {
            this.audioBitrateKbps = value;
            return this;
        }

        public Builder outputDirectory(Path value) {
            this.outputDirectory = value;
            return this;
        }

        public Builder includeThumbnail(boolean value) {
            this.includeThumbnail = value;
            return this;
        }

        public Builder embedMetadata(boolean value) {
            this.embedMetadata = value;
            return this;
        }

        public Builder downloadPlaylist(boolean value) {
            this.downloadPlaylist = value;
            return this;
        }

        public Builder playlistLimit(int value) {
            this.playlistLimit = value;
            return this;
        }

        public Builder playlistItemIndexes(List<Integer> value) {
            this.playlistItemIndexes = value == null ? List.of() : List.copyOf(value);
            return this;
        }

        public DownloadRequest build() {
            return new DownloadRequest(url, mediaType, videoQuality, audioFormat, audioBitrateKbps,
                    outputDirectory, includeThumbnail, embedMetadata, downloadPlaylist, playlistLimit, playlistItemIndexes);
        }
    }
}
