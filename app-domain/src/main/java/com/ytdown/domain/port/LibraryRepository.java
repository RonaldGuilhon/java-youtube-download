package com.ytdown.domain.port;

import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.Playlist;

import java.util.List;
import java.util.Optional;

/** Persistencia da biblioteca local e das playlists criadas pelo usuario. */
public interface LibraryRepository {

    // ---------------------------------------------------------------- faixas ----

    /** Insere ou atualiza a faixa (comparando pelo caminho do arquivo). */
    MediaTrack saveTrack(MediaTrack track);

    List<MediaTrack> findAllTracks();

    Optional<MediaTrack> findTrackById(long id);

    Optional<MediaTrack> findTrackByPath(String absolutePath);

    void deleteTrack(long id);

    // ------------------------------------------------------------ playlists ----

    Playlist savePlaylist(Playlist playlist);

    List<Playlist> findAllPlaylists();

    Optional<Playlist> findPlaylistById(long id);

    void deletePlaylist(long id);

    void addTrackToPlaylist(long playlistId, long trackId);

    void removeTrackFromPlaylist(long playlistId, long trackId);

    List<MediaTrack> findTracksByPlaylist(long playlistId);
}
