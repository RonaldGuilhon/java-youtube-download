package com.ytdown.desktop.service;

import com.ytdown.domain.model.DownloadResult;
import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.MediaType;
import com.ytdown.domain.model.Playlist;
import com.ytdown.domain.port.LibraryRepository;
import com.ytdown.infrastructure.media.MediaFileScanner;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Estado compartilhado da biblioteca local e das playlists.
 * <p>As listas observaveis sao a unica fonte de verdade para a interface,
 * evitando consultas repetidas ao banco.
 */
public final class LibraryService {

    private static final Logger log = LoggerFactory.getLogger(LibraryService.class);

    private final LibraryRepository repository;
    private final MediaFileScanner scanner;

    private final ObservableList<MediaTrack> tracks = FXCollections.observableArrayList();
    private final ObservableList<Playlist> playlists = FXCollections.observableArrayList();

    public LibraryService(LibraryRepository repository, MediaFileScanner scanner) {
        this.repository = repository;
        this.scanner = scanner;
    }

    public ObservableList<MediaTrack> tracks() {
        return tracks;
    }

    public ObservableList<Playlist> playlists() {
        return playlists;
    }

    /** Recarrega faixas e playlists do banco. */
    public void reload() {
        tracks.setAll(repository.findAllTracks());
        playlists.setAll(repository.findAllPlaylists());
    }

    /**
     * Registra o resultado de um download na biblioteca.
     *
     * @param result   resultado do yt-dlp
     * @param artist   canal/autor exibido na biblioteca
     * @param duration duracao conhecida (pode ser {@link Duration#ZERO})
     * @return faixa salva (ou null quando nao houver arquivo valido)
     */
    public MediaTrack registerDownload(DownloadResult result, String artist, Duration duration) {
        if (!result.success() || result.filePath() == null) {
            return null;
        }
        MediaTrack track = new MediaTrack(
                MediaTrack.NEW,
                result.title(),
                artist,
                result.filePath(),
                result.artworkPath(),
                duration == null ? Duration.ZERO : duration,
                result.mediaType() == null ? MediaType.AUDIO : result.mediaType(),
                java.time.Instant.now());
        MediaTrack saved = repository.saveTrack(track);
        refreshTracks();
        log.info("Faixa registrada: {} (id {})", saved.title(), saved.id());
        return saved;
    }

    /** Varre as pastas informadas e adiciona as midias ainda nao cadastradas. */
    public int importDirectories(List<Path> directories) {
        int imported = 0;
        for (MediaTrack candidate : scanner.scan(directories)) {
            String path = candidate.filePath().toAbsolutePath().toString();
            if (!repository.findTrackByPath(path).isPresent()) {
                repository.saveTrack(candidate);
                imported++;
            }
        }
        refreshTracks();
        return imported;
    }

    public void removeTrack(MediaTrack track) {
        if (track == null) {
            return;
        }
        deleteTrackFile(track);
        if (track.isPersisted()) {
            repository.deleteTrack(track.id());
        }
        refreshTracks();
        refreshPlaylists();
    }

    private void deleteTrackFile(MediaTrack track) {
        Path path = track.filePath();
        if (path == null) {
            return;
        }
        try {
            if (java.nio.file.Files.exists(path)) {
                java.nio.file.Files.delete(path);
                log.info("Arquivo de midia excluido: {}", path);
            }
        } catch (Exception e) {
            log.warn("Nao foi possivel excluir o arquivo de midia {}: {}", path, e.getMessage());
        }
    }

    public Playlist createPlaylist(String name) {
        Playlist created = repository.savePlaylist(Playlist.empty(name));
        refreshPlaylists();
        return created;
    }

    /** Busca playlist por nome (case-insensitive) ou cria se nao existir. */
    public Playlist ensurePlaylist(String name) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty()) {
            normalized = "Nova playlist";
        }
        for (Playlist existing : repository.findAllPlaylists()) {
            if (existing.name() != null && existing.name().trim().equalsIgnoreCase(normalized)) {
                return existing;
            }
        }
        Playlist created = repository.savePlaylist(Playlist.empty(normalized));
        refreshPlaylists();
        log.info("Playlist criada: {} (id {})", created.name(), created.id());
        return created;
    }

    public void renamePlaylist(Playlist playlist) {
        repository.savePlaylist(playlist);
        refreshPlaylists();
    }

    public void deletePlaylist(Playlist playlist) {
        if (playlist.isPersisted()) {
            repository.deletePlaylist(playlist.id());
        }
        refreshPlaylists();
    }

    public void addToPlaylist(Playlist playlist, MediaTrack track) {
        if (playlist == null || !playlist.isPersisted() || !track.isPersisted()) {
            return;
        }
        repository.addTrackToPlaylist(playlist.id(), track.id());
        refreshPlaylists();
    }

    public void removeFromPlaylist(Playlist playlist, MediaTrack track) {
        if (playlist == null || !playlist.isPersisted() || !track.isPersisted()) {
            return;
        }
        repository.removeTrackFromPlaylist(playlist.id(), track.id());
        refreshPlaylists();
    }

    public List<MediaTrack> tracksOf(Playlist playlist) {
        if (playlist == null || !playlist.isPersisted()) {
            return Collections.emptyList();
        }
        return repository.findTracksByPlaylist(playlist.id());
    }

    public Optional<MediaTrack> trackById(long id) {
        return repository.findTrackById(id);
    }

    private void refreshTracks() {
        List<MediaTrack> snapshot = repository.findAllTracks();
        runOnFx(() -> tracks.setAll(snapshot));
    }

    private void refreshPlaylists() {
        List<Playlist> snapshot = repository.findAllPlaylists();
        runOnFx(() -> playlists.setAll(snapshot));
    }

    private static void runOnFx(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }

    public void close() {
        if (repository instanceof AutoCloseable) {
            try {
                ((AutoCloseable) repository).close();
            } catch (Exception ex) {
                log.warn("Falha ao fechar o repositorio: {}", ex.getMessage());
            }
        }
    }
}
