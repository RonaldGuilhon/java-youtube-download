package com.ytdown.infrastructure.persistence;

import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.MediaType;
import com.ytdown.domain.model.Playlist;
import com.ytdown.domain.port.LibraryRepository;
import com.ytdown.domain.port.SettingsStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Persistencia da biblioteca, das playlists e das preferencias em SQLite.
 * <p>Uma unica conexao e compartilhada e todos os metodos sao sincronizados,
 * garantindo uso seguro a partir da thread da interface e das threads de download.
 */
public final class SqliteLibraryRepository implements LibraryRepository, SettingsStore, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(SqliteLibraryRepository.class);

    private static final String CREATE_TRACKS = """
            CREATE TABLE IF NOT EXISTS tracks (
                id               INTEGER PRIMARY KEY AUTOINCREMENT,
                title            TEXT    NOT NULL,
                artist           TEXT    NOT NULL DEFAULT 'Desconhecido',
                file_path        TEXT    NOT NULL UNIQUE,
                artwork_path     TEXT,
                duration_seconds INTEGER NOT NULL DEFAULT 0,
                media_type       TEXT    NOT NULL,
                added_at         TEXT    NOT NULL
            )""";

    private static final String CREATE_PLAYLISTS = """
            CREATE TABLE IF NOT EXISTS playlists (
                id         INTEGER PRIMARY KEY AUTOINCREMENT,
                name       TEXT    NOT NULL,
                created_at TEXT    NOT NULL
            )""";

    private static final String CREATE_PLAYLIST_TRACKS = """
            CREATE TABLE IF NOT EXISTS playlist_tracks (
                playlist_id INTEGER NOT NULL,
                track_id    INTEGER NOT NULL,
                position    INTEGER NOT NULL,
                PRIMARY KEY (playlist_id, track_id),
                FOREIGN KEY (playlist_id) REFERENCES playlists (id) ON DELETE CASCADE,
                FOREIGN KEY (track_id)    REFERENCES tracks (id)    ON DELETE CASCADE
            )""";

    private static final String CREATE_SETTINGS = """
            CREATE TABLE IF NOT EXISTS settings (
                key   TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )""";

    private final Connection connection;

    public SqliteLibraryRepository(Path databaseFile) {
        try {
            Path parent = databaseFile.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.toAbsolutePath());
            this.connection.setAutoCommit(true);
            initializeSchema();
            log.info("Banco de dados inicializado em {}", databaseFile.toAbsolutePath());
        } catch (Exception ex) {
            throw new IllegalStateException("Nao foi possivel abrir o banco de dados " + databaseFile, ex);
        }
    }

    private void initializeSchema() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute(CREATE_TRACKS);
            statement.execute(CREATE_PLAYLISTS);
            statement.execute(CREATE_PLAYLIST_TRACKS);
            statement.execute(CREATE_SETTINGS);
        }
    }

    // ---------------------------------------------------------------- faixas ----

    @Override
    public synchronized MediaTrack saveTrack(MediaTrack track) {
        String path = track.filePath().toAbsolutePath().toString();
        try {
            Optional<MediaTrack> existing = findTrackByPath(path);
            if (existing.isPresent()) {
                MediaTrack current = existing.get();
                try (PreparedStatement statement = connection.prepareStatement("""
                        UPDATE tracks SET title = ?, artist = ?, artwork_path = ?, duration_seconds = ?,
                                          media_type = ?
                        WHERE id = ?""")) {
                    statement.setString(1, track.title());
                    statement.setString(2, track.artist());
                    statement.setString(3, track.artworkPath() == null ? null : track.artworkPath().toAbsolutePath().toString());
                    statement.setLong(4, track.duration().getSeconds());
                    statement.setString(5, track.mediaType().name());
                    statement.setLong(6, current.id());
                    statement.executeUpdate();
                }
                return new MediaTrack(current.id(), track.title(), track.artist(), track.filePath(),
                        track.artworkPath(), track.duration(), track.mediaType(), current.addedAt());
            }

            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO tracks (title, artist, file_path, artwork_path, duration_seconds, media_type, added_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)""", Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, track.title());
                statement.setString(2, track.artist());
                statement.setString(3, path);
                statement.setString(4, track.artworkPath() == null ? null : track.artworkPath().toAbsolutePath().toString());
                statement.setLong(5, track.duration().getSeconds());
                statement.setString(6, track.mediaType().name());
                statement.setString(7, track.addedAt().toString());
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    long id = keys.next() ? keys.getLong(1) : MediaTrack.NEW;
                    return new MediaTrack(id, track.title(), track.artist(), track.filePath(),
                            track.artworkPath(), track.duration(), track.mediaType(), track.addedAt());
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao salvar a faixa: " + ex.getMessage(), ex);
        }
    }

    @Override
    public synchronized List<MediaTrack> findAllTracks() {
        List<MediaTrack> tracks = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, title, artist, file_path, artwork_path, duration_seconds, media_type, added_at
                FROM tracks ORDER BY added_at DESC, title COLLATE NOCASE""");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                tracks.add(mapTrack(rows));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao listar a biblioteca: " + ex.getMessage(), ex);
        }
        return tracks;
    }

    @Override
    public synchronized Optional<MediaTrack> findTrackById(long id) {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, title, artist, file_path, artwork_path, duration_seconds, media_type, added_at
                FROM tracks WHERE id = ?""")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapTrack(rows)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao buscar a faixa: " + ex.getMessage(), ex);
        }
    }

    @Override
    public synchronized Optional<MediaTrack> findTrackByPath(String absolutePath) {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, title, artist, file_path, artwork_path, duration_seconds, media_type, added_at
                FROM tracks WHERE file_path = ?""")) {
            statement.setString(1, absolutePath);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapTrack(rows)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao buscar a faixa: " + ex.getMessage(), ex);
        }
    }

    @Override
    public synchronized void deleteTrack(long id) {
        executeUpdate("DELETE FROM tracks WHERE id = ?", id);
    }

    // ------------------------------------------------------------ playlists ----

    @Override
    public synchronized Playlist savePlaylist(Playlist playlist) {
        try {
            if (playlist.isPersisted()) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE playlists SET name = ? WHERE id = ?")) {
                    statement.setString(1, playlist.name());
                    statement.setLong(2, playlist.id());
                    statement.executeUpdate();
                }
                return findPlaylistById(playlist.id()).orElse(playlist);
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO playlists (name, created_at) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, playlist.name());
                statement.setString(2, playlist.createdAt().toString());
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    long id = keys.next() ? keys.getLong(1) : Playlist.NEW;
                    Playlist created = new Playlist(id, playlist.name(), playlist.createdAt(), playlist.trackIds());
                    for (Long trackId : playlist.trackIds()) {
                        addTrackToPlaylist(id, trackId);
                    }
                    return created;
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao salvar a playlist: " + ex.getMessage(), ex);
        }
    }

    @Override
    public synchronized List<Playlist> findAllPlaylists() {
        List<Playlist> playlists = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, name, created_at FROM playlists ORDER BY name COLLATE NOCASE");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                long id = rows.getLong("id");
                playlists.add(new Playlist(id, rows.getString("name"),
                        parseInstant(rows.getString("created_at")), trackIdsOf(id)));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao listar as playlists: " + ex.getMessage(), ex);
        }
        return playlists;
    }

    @Override
    public synchronized Optional<Playlist> findPlaylistById(long id) {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, name, created_at FROM playlists WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                if (rows.next()) {
                    return Optional.of(new Playlist(rows.getLong("id"), rows.getString("name"),
                            parseInstant(rows.getString("created_at")), trackIdsOf(id)));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao buscar a playlist: " + ex.getMessage(), ex);
        }
    }

    @Override
    public synchronized void deletePlaylist(long id) {
        executeUpdate("DELETE FROM playlists WHERE id = ?", id);
    }

    @Override
    public synchronized void addTrackToPlaylist(long playlistId, long trackId) {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT OR IGNORE INTO playlist_tracks (playlist_id, track_id, position)
                VALUES (?, ?, COALESCE((SELECT MAX(position) + 1 FROM playlist_tracks WHERE playlist_id = ?), 0))""")) {
            statement.setLong(1, playlistId);
            statement.setLong(2, trackId);
            statement.setLong(3, playlistId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao adicionar a faixa na playlist: " + ex.getMessage(), ex);
        }
    }

    @Override
    public synchronized void removeTrackFromPlaylist(long playlistId, long trackId) {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM playlist_tracks WHERE playlist_id = ? AND track_id = ?")) {
            statement.setLong(1, playlistId);
            statement.setLong(2, trackId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao remover a faixa da playlist: " + ex.getMessage(), ex);
        }
    }

    @Override
    public synchronized List<MediaTrack> findTracksByPlaylist(long playlistId) {
        List<MediaTrack> tracks = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT t.id, t.title, t.artist, t.file_path, t.artwork_path, t.duration_seconds,
                       t.media_type, t.added_at
                FROM tracks t
                JOIN playlist_tracks pt ON pt.track_id = t.id
                WHERE pt.playlist_id = ?
                ORDER BY pt.position""")) {
            statement.setLong(1, playlistId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    tracks.add(mapTrack(rows));
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao listar as faixas da playlist: " + ex.getMessage(), ex);
        }
        return tracks;
    }

    // --------------------------------------------------------- preferencias ----

    @Override
    public synchronized Optional<String> get(String key) {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT value FROM settings WHERE key = ?")) {
            statement.setString(1, key);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.ofNullable(rows.getString("value")) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao ler a preferencia " + key + ": " + ex.getMessage(), ex);
        }
    }

    @Override
    public synchronized void put(String key, String value) {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO settings (key, value) VALUES (?, ?)
                ON CONFLICT(key) DO UPDATE SET value = excluded.value""")) {
            statement.setString(1, key);
            statement.setString(2, value);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao gravar a preferencia " + key + ": " + ex.getMessage(), ex);
        }
    }

    // -------------------------------------------------------------- internos ----

    private List<Long> trackIdsOf(long playlistId) throws SQLException {
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT track_id FROM playlist_tracks WHERE playlist_id = ? ORDER BY position")) {
            statement.setLong(1, playlistId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    ids.add(rows.getLong(1));
                }
            }
        }
        return ids;
    }

    private void executeUpdate(String sql, long id) {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Falha ao executar a operacao: " + ex.getMessage(), ex);
        }
    }

    private static MediaTrack mapTrack(ResultSet rows) throws SQLException {
        String artwork = rows.getString("artwork_path");
        return new MediaTrack(
                rows.getLong("id"),
                rows.getString("title"),
                rows.getString("artist"),
                Path.of(rows.getString("file_path")),
                artwork == null || artwork.isBlank() ? null : Path.of(artwork),
                Duration.ofSeconds(rows.getLong("duration_seconds")),
                parseMediaType(rows.getString("media_type")),
                parseInstant(rows.getString("added_at")));
    }

    private static MediaType parseMediaType(String value) {
        try {
            return MediaType.valueOf(value);
        } catch (IllegalArgumentException ex) {
            return MediaType.AUDIO;
        }
    }

    private static Instant parseInstant(String value) {
        try {
            return Instant.parse(value);
        } catch (RuntimeException ex) {
            return Instant.now();
        }
    }

    @Override
    public synchronized void close() {
        try {
            if (!connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException ex) {
            log.warn("Falha ao fechar o banco de dados: {}", ex.getMessage());
        }
    }
}
