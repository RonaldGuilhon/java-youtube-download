package com.ytdown.infrastructure.ytdlp;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interpreta a saida de texto do yt-dlp: progresso, destinos de arquivo
 * e linhas de pos-processamento.
 */
public final class YtDlpOutputParser {

    /** Prefixo da linha de progresso gerada por {@code --progress-template}. */
    private static final String PROGRESS_PREFIX = "YTDOWN|";

    private static final Pattern ITEM_PATTERN =
            Pattern.compile("Downloading item (\\d+) of (\\d+)");

    private static final Pattern MERGE_PATTERN =
            Pattern.compile("Merging formats into \"(.+)\"$");

    private static final Set<String> POST_PROCESSING_PREFIXES = Set.of(
            "[ExtractAudio]", "[Merger]", "[Metadata]", "[EmbedThumbnail]", "[FixupM3u8]",
            "[FixupM4a]", "[FixupStretched]", "[VideoConvertor]", "[VideoRemuxer]",
            "[ThumbnailsConvertor]", "[MetadataParser]");

    private YtDlpOutputParser() {
    }

    /** Dados numéricos de uma linha de progresso. */
    public record ProgressData(
            long downloadedBytes,
            long totalBytes,
            double speedBytesPerSecond,
            long etaSeconds,
            double percentage
    ) {
    }

    public static boolean isProgressLine(String line) {
        return line != null && line.startsWith(PROGRESS_PREFIX);
    }

    public static boolean isPostProcessing(String line) {
        if (line == null || !line.startsWith("[")) {
            return false;
        }
        for (String prefix : POST_PROCESSING_PREFIXES) {
            if (line.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public static Optional<ProgressData> parseProgress(String line) {
        if (!isProgressLine(line)) {
            return Optional.empty();
        }
        String[] parts = line.split("\\|", -1);
        if (parts.length < 7) {
            return Optional.empty();
        }
        long downloaded = parseLong(parts[1]);
        long total = parseLong(parts[2]);
        if (total <= 0) {
            total = parseLong(parts[3]);
        }
        double speed = parseDouble(parts[4]);
        long eta = parseLong(parts[5]);
        double percent = parseDouble(parts[6]);
        if (percent < 0 && total > 0) {
            percent = (downloaded * 100d) / total;
        }
        return Optional.of(new ProgressData(downloaded, total, speed, eta, percent));
    }

    /** Le a posicao do item atual dentro da playlist: {@code [indice, total]}. */
    public static Optional<int[]> parseItemIndex(String line) {
        Matcher matcher = ITEM_PATTERN.matcher(line == null ? "" : line);
        if (matcher.find()) {
            return Optional.of(new int[]{Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2))});
        }
        return Optional.empty();
    }

    /** Extrai o caminho do arquivo gerado, quando a linha informar um destino. */
    public static Optional<Path> parseDestination(String line) {
        if (line == null || line.isBlank()) {
            return Optional.empty();
        }
        if (line.startsWith("[download] Destination: ")) {
            return path(line.substring("[download] Destination: ".length()));
        }
        if (line.startsWith("[ExtractAudio] Destination: ")) {
            return path(line.substring("[ExtractAudio] Destination: ".length()));
        }
        if (line.startsWith("[ExtractAudio] Not converting audio ")) {
            return Optional.empty();
        }
        Matcher merge = MERGE_PATTERN.matcher(line);
        if (merge.find()) {
            return path(merge.group(1));
        }
        int already = line.indexOf(" has already been downloaded");
        if (already > 0 && line.startsWith("[download] ")) {
            return path(line.substring("[download] ".length(), already));
        }
        return Optional.empty();
    }

    /** Acumula destinos sem repeticao e preservando a ordem. */
    public static void collectDestination(Set<Path> destinations, String line) {
        parseDestination(line).ifPresent(destinations::add);
    }

    public static List<Path> uniqueDestinations(Set<Path> destinations) {
        return new ArrayList<>(new LinkedHashSet<>(destinations));
    }

    private static Optional<Path> path(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Path.of(value));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    private static long parseLong(String value) {
        if (value == null) {
            return 0;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("NA")) {
            return 0;
        }
        try {
            return (long) Double.parseDouble(trimmed);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static double parseDouble(String value) {
        if (value == null) {
            return -1;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("NA")) {
            return -1;
        }
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }
}
