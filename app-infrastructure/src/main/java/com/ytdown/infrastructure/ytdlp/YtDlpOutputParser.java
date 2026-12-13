package com.ytdown.infrastructure.ytdlp;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interpreta as linhas emitidas pelo yt-dlp (stdout/stderr).
 */
public final class YtDlpOutputParser {

    private static final String PROGRESS_PREFIX = "YTDOWN|";

    private static final Pattern ITEM_PATTERN =
            Pattern.compile("Downloading item (\\d+) of (\\d+)");

    private static final Pattern MERGE_PATTERN =
            Pattern.compile("Merging formats into \"(.+)\"$");

    private static final Set<String> POST_PROCESSING_PREFIXES = new LinkedHashSet<String>(Arrays.asList(
            "[ExtractAudio]", "[Merger]", "[Metadata]", "[EmbedThumbnail]", "[FixupM3u8]",
            "[FixupM4a]", "[FixupStretched]", "[VideoConvertor]", "[VideoRemuxer]",
            "[ThumbnailsConvertor]", "[MetadataParser]"));

    private YtDlpOutputParser() {
    }

    /** Dados numéricos de uma linha de progresso. */
    public static final class ProgressData {
        private final long downloadedBytes;
        private final long totalBytes;
        private final double speedBytesPerSecond;
        private final long etaSeconds;
        private final double percentage;

        public ProgressData(long downloadedBytes, long totalBytes, double speedBytesPerSecond, long etaSeconds, double percentage) {
            this.downloadedBytes = downloadedBytes;
            this.totalBytes = totalBytes;
            this.speedBytesPerSecond = speedBytesPerSecond;
            this.etaSeconds = etaSeconds;
            this.percentage = percentage;
        }

        public long downloadedBytes() { return downloadedBytes; }
        public long totalBytes() { return totalBytes; }
        public double speedBytesPerSecond() { return speedBytesPerSecond; }
        public long etaSeconds() { return etaSeconds; }
        public double percentage() { return percentage; }
    }

    public static boolean isPostProcessingLine(String line) {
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

    /** Lê a linha no formato {@code YTDOWN|baixados|total|estimado|velocidade|eta|percentual}. */
    public static Optional<ProgressData> parseProgress(String line) {
        if (line == null) {
            return Optional.empty();
        }
        if (line.startsWith(PROGRESS_PREFIX)) {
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
            double percentage = parsePercent(parts[6]);

            if (percentage < 0 && total > 0 && downloaded >= 0) {
                percentage = (downloaded * 100d) / total;
            }
            if (percentage < 0 && downloaded < 0 && total < 0 && speed < 0 && eta < 0) {
                return Optional.empty();
            }
            return Optional.of(new ProgressData(downloaded, total, speed, eta, percentage));
        }

        // Fallback: standard yt-dlp progress lines, e.g.
        // [download]  12.3% of 50.00MiB at 2.00MiB/s ETA 00:20
        if (line.startsWith("[download]") && line.indexOf('%') >= 0) {
            Double pct = extractPercent(line);
            if (pct != null) {
                return Optional.of(new ProgressData(-1, -1, -1, -1, pct.doubleValue()));
            }
        }
        return Optional.empty();
    }

    private static Double extractPercent(String line) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)%")
                .matcher(line == null ? "" : line);
        if (m.find()) {
            try {
                return Double.valueOf(Double.parseDouble(m.group(1)));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static double parsePercent(String raw) {
        if (raw == null) {
            return -1;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("NA")) {
            return -1;
        }
        // yt-dlp may emit "12.3%" or "~ 12.3%"
        trimmed = trimmed.replace("%", "").replace("~", "").trim();
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    /** Extrai "item X de Y" das mensagens do yt-dlp. */
    public static Optional<int[]> parseItemIndex(String line) {
        Matcher matcher = ITEM_PATTERN.matcher(line == null ? "" : line);
        if (!matcher.find()) {
            return Optional.empty();
        }
        return Optional.of(new int[] {Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))});
    }

    /**
     * Descobre um caminho de arquivo anunciado pelo yt-dlp.
     */
    public static Optional<Path> parseDestination(String line) {
        if (line == null || line.trim().isEmpty()) {
            return Optional.empty();
        }

        if (line.startsWith("[download] Destination: ")) {
            return path(line.substring("[download] Destination: ".length()));
        }
        if (line.startsWith("[ExtractAudio] Destination: ")) {
            return path(line.substring("[ExtractAudio] Destination: ".length()));
        }
        if (line.startsWith("[ExtractAudio] Not converting audio ")) {
            String value = line.substring("[ExtractAudio] Not converting audio ".length()).trim();
            if (value.endsWith("; file is already in target format")) {
                value = value.substring(0, value.length() - "; file is already in target format".length());
            }
            return path(value);
        }

        int already = line.indexOf(" has already been downloaded");
        if (already > 0 && line.startsWith("[download] ")) {
            return path(line.substring("[download] ".length(), already));
        }

        Matcher merge = MERGE_PATTERN.matcher(line);
        if (merge.find()) {
            return path(merge.group(1));
        }
        return Optional.empty();
    }

    public static List<Path> distinctExisting(List<Path> paths) {
        LinkedHashSet<Path> unique = new LinkedHashSet<Path>();
        for (Path path : paths) {
            if (path != null) {
                unique.add(path.toAbsolutePath().normalize());
            }
        }
        return new ArrayList<Path>(unique);
    }

    private static Optional<Path> path(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Paths.get(value));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private static long parseLong(String raw) {
        if (raw == null) {
            return -1;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("NA")) {
            return -1;
        }
        try {
            return (long) Double.parseDouble(trimmed);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static double parseDouble(String raw) {
        if (raw == null) {
            return -1;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("NA")) {
            return -1;
        }
        trimmed = trimmed.replace("%", "").replace("~", "").trim();
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    /** Detecta linha de "ja baixado" / arquivo pulado pelo yt-dlp. */
    public static boolean isAlreadyDownloadedLine(String line) {
        if (line == null) {
            return false;
        }
        return line.indexOf(" has already been downloaded") > 0
                || line.indexOf("has already been recorded in the archive") > 0;
    }

    public static boolean isErrorLine(String line) {
        return line != null && line.startsWith("ERROR:");
    }
}
