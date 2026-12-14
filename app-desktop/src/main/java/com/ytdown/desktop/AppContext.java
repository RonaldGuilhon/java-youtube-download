package com.ytdown.desktop;

import com.ytdown.desktop.service.LibraryService;
import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.infrastructure.Infrastructure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

/**
 * Contexto da aplicacao: monta a infraestrutura, os servicos de interface
 * e mantem as preferencias (pasta de destino, ultimo estado do player).
 */
public final class AppContext implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AppContext.class);

    public static final String KEY_OUTPUT_DIRECTORY = "output.directory";
    public static final String KEY_AUDIO_FORMAT = "audio.format";
    public static final String KEY_AUDIO_BITRATE = "audio.bitrate";
    public static final String KEY_VIDEO_QUALITY = "video.quality";
    public static final String KEY_VOLUME = "player.volume";
    public static final String KEY_SHUFFLE = "player.shuffle";

    private final Infrastructure infrastructure;
    private final LibraryService libraryService;
    private final PlaybackService playbackService;
    private final Path dataDirectory;

    private AppContext(Infrastructure infrastructure, Path dataDirectory) {
        this.infrastructure = infrastructure;
        this.dataDirectory = dataDirectory;
        this.playbackService = new PlaybackService(infrastructure.tools());
        this.libraryService = new LibraryService(infrastructure.library(), infrastructure.scanner());
    }

    public static AppContext bootstrap() {
        Path dataDirectory = resolveDataDirectory();
        Infrastructure infrastructure = Infrastructure.create(dataDirectory);
        AppContext context = new AppContext(infrastructure, dataDirectory);
        context.libraryService.reload();
        context.applyStoredPreferences();
        log.info("Aplicacao inicializada. {}", infrastructure.tools().diagnostic());
        return context;
    }

    /** Pasta onde ficam banco, configuracoes e caches do aplicativo. */
    public Path dataDirectory() {
        return dataDirectory;
    }

    private static Path resolveDataDirectory() {
        String configured = System.getProperty("ytdown.data.dir");
        if (configured != null && !configured.trim().isEmpty()) {
            return Paths.get(configured.trim()).toAbsolutePath();
        }
        return Paths.get(System.getProperty("user.home"), ".ytdown");
    }

    private void applyStoredPreferences() {
        playbackService.setShuffle(Boolean.parseBoolean(settings().get(KEY_SHUFFLE, "false")));
        settings().get(KEY_VOLUME).ifPresent(value -> {
            try {
                playbackService.setVolume(Double.parseDouble(value));
            } catch (NumberFormatException ignored) {
                // preferencia invalida: mantem o padrao
            }
        });
    }

    public Infrastructure infrastructure() {
        return infrastructure;
    }

    public LibraryService library() {
        return libraryService;
    }

    public PlaybackService player() {
        return playbackService;
    }

    public com.ytdown.domain.port.SettingsStore settings() {
        return infrastructure.settings();
    }

    /** Pasta de destino dos downloads, com fallback para {@code ~/Downloads/YouTube}. */
    public Path outputDirectory() {
        Optional<String> configured = settings().get(KEY_OUTPUT_DIRECTORY);
        Path directory = null;
        if (configured.isPresent() && !configured.get().trim().isEmpty()) {
            directory = Paths.get(configured.get());
        }
        if (directory == null) {
            directory = Paths.get(System.getProperty("user.home"), "Downloads", "YouTube");
        }
        try {
            Files.createDirectories(directory);
        } catch (Exception ex) {
            log.warn("Nao foi possivel criar a pasta de destino {}: {}", directory, ex.getMessage());
        }
        return directory;
    }

    public void setOutputDirectory(Path directory) {
        settings().put(KEY_OUTPUT_DIRECTORY, directory.toAbsolutePath().toString());
    }

    public boolean toolsReady() {
        return infrastructure.tools().isReady();
    }

    @Override
    public void close() {
        playbackService.dispose();
        libraryService.close();
        infrastructure.close();
    }
}
