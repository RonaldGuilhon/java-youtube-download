package com.ytdown.infrastructure.media;

import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.MediaType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Varre uma pasta em busca de arquivos de midia, gerando faixas para a biblioteca.
 * <p>O nome do arquivo segue o padrao {@code Titulo [id].extensao}, definido pelo yt-dlp.
 */
public final class MediaFileScanner {

    private static final Pattern NAME_PATTERN = Pattern.compile("^(.*)\\[([A-Za-z0-9_-]{6,})]$");
    private static final List<String> IMAGE_EXTENSIONS = Arrays.asList("jpg", "jpeg", "png", "webp");
    private static final int MAX_FILES = 2000;

    /**
     * Verifica se o arquivo e uma midia suportada.
     */
    public boolean isSupported(Path file) {
        return Files.isRegularFile(file) && detectType(file).isPresent();
    }

    public Optional<MediaType> detectType(Path file) {
        String extension = extensionOf(file.getFileName().toString());
        for (MediaType type : MediaType.values()) {
            if (type.matchesExtension(extension)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    /**
     * Varre recursivamente as pastas informadas (ate 3 niveis) e devolve as
     * midias encontradas, ordenadas por nome.
     */
    public List<MediaTrack> scan(List<Path> directories) {
        List<MediaTrack> tracks = new ArrayList<>();
        for (Path directory : directories) {
            if (directory == null || !Files.isDirectory(directory)) {
                continue;
            }
            try (Stream<Path> stream = Files.walk(directory, 3)) {
                stream.filter(Files::isRegularFile)
                        .limit(MAX_FILES)
                        .map(this::describe)
                        .filter(Optional::isPresent)
                        .map(Optional::get)
                        .sorted(Comparator.comparing(MediaTrack::title, String.CASE_INSENSITIVE_ORDER))
                        .forEach(tracks::add);
            } catch (IOException ex) {
                // pasta inacessivel: simplesmente ignorada
            }
        }
        return tracks;
    }

    /** Converte um arquivo em faixa, deduzindo titulo e id a partir do nome. */
    public Optional<MediaTrack> describe(Path file) {
        return detectType(file).map(type -> {
            String base = stripExtension(file.getFileName().toString());
            Matcher matcher = NAME_PATTERN.matcher(base);
            String title = base;
            String artist = "Desconhecido";
            if (matcher.matches()) {
                title = matcher.group(1).trim();
                artist = "YouTube";
            }
            if (title.trim().isEmpty()) {
                title = base;
            }
            return new MediaTrack(MediaTrack.NEW, title, artist, file, findArtwork(file),
                    java.time.Duration.ZERO, type, addedAt(file));
        });
    }

    private static Instant addedAt(Path file) {
        try {
            return Files.getLastModifiedTime(file).toInstant();
        } catch (IOException ex) {
            return Instant.now();
        }
    }

    private static Path findArtwork(Path mediaFile) {
        String base = stripExtension(mediaFile.getFileName().toString());
        Path parent = mediaFile.getParent();
        if (parent == null) {
            return null;
        }
        for (String extension : IMAGE_EXTENSIONS) {
            Path candidate = parent.resolve(base + "." + extension);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 && dot < fileName.length() - 1
                ? fileName.substring(dot + 1).toLowerCase()
                : "";
    }
}
