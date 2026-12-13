package com.ytdown.infrastructure.ytdlp;

import com.ytdown.domain.exception.DownloadException;
import com.ytdown.domain.model.AudioFormat;
import com.ytdown.domain.model.DownloadProgress;
import com.ytdown.domain.model.DownloadRequest;
import com.ytdown.domain.model.DownloadResult;
import com.ytdown.domain.model.MediaType;
import com.ytdown.domain.port.MediaDownloader;
import com.ytdown.domain.port.ProgressListener;
import com.ytdown.infrastructure.tool.ToolResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Motor de download baseado no executavel {@code yt-dlp}.
 * <p>Suporta video (com merge para MP4), apenas audio (conversao via ffmpeg),
 * videos individuais e playlists completas, com progresso em tempo real.
 */
public final class YtDlpMediaDownloader implements MediaDownloader {

    private static final Logger log = LoggerFactory.getLogger(YtDlpMediaDownloader.class);

    /** Identificador do video no final do nome do arquivo: {@code Titulo [dQw4w9WgXcQ].mp4}. */
    private static final Pattern ID_PATTERN = Pattern.compile("\\[([A-Za-z0-9_-]{6,})\\]");

    private static final List<String> IMAGE_EXTENSIONS = Arrays.asList("jpg", "jpeg", "png", "webp");

    private static final int MAX_FALLBACK_SCAN = 500;

    private final ToolResolver tools;
    private final AtomicReference<Process> runningProcess = new AtomicReference<>();

    private volatile boolean busy;
    private volatile boolean cancelled;

    public YtDlpMediaDownloader(ToolResolver tools) {
        this.tools = tools;
    }

    @Override
    public List<DownloadResult> download(DownloadRequest request, ProgressListener listener) {
        ProgressListener progress = listener == null ? ProgressListener.NOOP : listener;
        Path outputDirectory = request.outputDirectory();
        try {
            Files.createDirectories(outputDirectory);
        } catch (IOException ex) {
            throw new DownloadException("Nao foi possivel criar a pasta de destino: " + outputDirectory, ex);
        }

        List<String> command = buildCommand(request, outputDirectory);
        log.info("yt-dlp {}", String.join(" ", command));

        Instant startedAt = Instant.now();
        Set<Path> destinations = new LinkedHashSet<>();

        cancelled = false;
        busy = true;
        progress.onProgress(DownloadProgress.starting(request.url()));

        int exitCode;
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            runningProcess.set(process);
            final int[] currentItem = new int[] {0, 0};

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    handleLine(line, destinations, progress, currentItem);
                }
            }
            exitCode = process.waitFor();
        } catch (IOException ex) {
            throw new DownloadException("Falha ao executar o yt-dlp: " + ex.getMessage(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Collections.singletonList(DownloadResult.failure("", request.mediaType(), "Download interrompido."));
        } finally {
            busy = false;
            runningProcess.set(null);
        }

        List<DownloadResult> results = collectResults(destinations, outputDirectory, startedAt, request.mediaType());

        if (cancelled) {
            progress.onProgress(DownloadProgress.message(DownloadProgress.Stage.FAILED, "Download cancelado pelo usuario."));
            return results;
        }
        if (exitCode != 0 && results.isEmpty()) {
            String error = "O yt-dlp terminou com codigo " + exitCode + ". Consulte o log para detalhes.";
            progress.onProgress(DownloadProgress.message(DownloadProgress.Stage.FAILED, error));
            return Collections.singletonList(DownloadResult.failure("", request.mediaType(), error));
        }
        if (exitCode != 0) {
            progress.onProgress(DownloadProgress.message(DownloadProgress.Stage.FAILED,
                    "O yt-dlp terminou com codigo " + exitCode + " (alguns itens podem ter falhado)."));
        }
        progress.onProgress(DownloadProgress.message(DownloadProgress.Stage.COMPLETED,
                "Concluido: " + results.size() + " arquivo(s) em " + outputDirectory));
        return results;
    }

    @Override
    public void cancel() {
        cancelled = true;
        Process process = runningProcess.get();
        if (process != null && process.isAlive()) {
            log.info("Cancelando download em andamento");
            process.destroy();
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    @Override
    public boolean isBusy() {
        return busy;
    }

    @Override
    public void close() {
        cancel();
    }

    // -------------------------------------------------------------- comando ----

    private List<String> buildCommand(DownloadRequest request, Path outputDirectory) {
        List<String> command = new ArrayList<>();
        command.add(tools.requireYtDlp().toString());
        command.add("--ignore-config");
        command.add("--no-warnings");
        command.add("--newline");
        command.add("--progress");
        command.add("--progress-template");
        command.add("download:YTDOWN|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|"
                + "%(progress.total_bytes_estimate)s|%(progress.speed)s|%(progress.eta)s|%(progress.percent)s");
        command.add("--retries");
        command.add("5");
        command.add("--concurrent-fragments");
        command.add("4");
        command.add("--no-overwrites");
        command.add("--windows-filenames");
        command.add("--ignore-errors");
        command.add("-P");
        command.add(outputDirectory.toAbsolutePath().toString());
        command.add("-o");
        command.add("%(title)s [%(id)s].%(ext)s");

        tools.ffmpegDirectory().ifPresent(directory -> {
            command.add("--ffmpeg-location");
            command.add(directory.toAbsolutePath().toString());
        });

        if (request.downloadPlaylist()) {
            command.add("--yes-playlist");
            if (!request.playlistItemIndexes().isEmpty()) {
                command.add("--playlist-items");
                command.add(joinPlaylistItems(request.playlistItemIndexes()));
            } else if (request.playlistLimit() > 0) {
                command.add("--playlist-end");
                command.add(String.valueOf(request.playlistLimit()));
            }
        } else {
            command.add("--no-playlist");
        }

        if (request.isAudioOnly()) {
            AudioFormat format = request.audioFormat();
            command.add("-f");
            command.add("bestaudio/best");
            command.add("--extract-audio");
            command.add("--audio-format");
            command.add(format.extension());
            command.add("--audio-quality");
            command.add(request.audioBitrateKbps() + "K");
        } else {
            command.add("-f");
            command.add(request.videoQuality().formatSelector());
            command.add("--merge-output-format");
            command.add("mp4");
        }

        if (request.embedMetadata() && tools.isFfmpegAvailable()) {
            command.add("--embed-metadata");
        }
        if (request.includeThumbnail() && tools.isFfmpegAvailable()) {
            command.add("--write-thumbnail");
            command.add("--convert-thumbnails");
            command.add("jpg");
        }

        command.add(request.url());
        return command;
    }

    // ------------------------------------------------------------- leitura ----

    private void handleLine(String line, Set<Path> destinations, ProgressListener listener, int[] currentItem) {
        java.util.Optional<int[]> item = YtDlpOutputParser.parseItemIndex(line);
        if (item.isPresent()) {
            int[] index = item.get();
            currentItem[0] = index[0];
            currentItem[1] = index[1];
            listener.onProgress(new DownloadProgress(
                    "", index[0], index[1], -1, 0, 0, 0, 0,
                    DownloadProgress.Stage.STARTING, "Item " + index[0] + " de " + index[1]));
        }

        java.util.Optional<YtDlpOutputParser.ProgressData> progressData = YtDlpOutputParser.parseProgress(line);
        if (progressData.isPresent()) {
            YtDlpOutputParser.ProgressData data = progressData.get();
            listener.onProgress(new DownloadProgress(
                    "", currentItem[0], currentItem[1], data.percentage(), data.downloadedBytes(), data.totalBytes(),
                    data.speedBytesPerSecond(), data.etaSeconds(),
                    DownloadProgress.Stage.DOWNLOADING, ""));
            return;
        }

        java.util.Optional<Path> destination = YtDlpOutputParser.parseDestination(line);
        if (destination.isPresent()) {
            Path dest = destination.get().toAbsolutePath().normalize();
            destinations.add(dest);
            boolean already = YtDlpOutputParser.isAlreadyDownloadedLine(line);
            listener.onProgress(new DownloadProgress(
                    friendlyName(dest), currentItem[0], currentItem[1], 100, 0, 0, 0, 0,
                    already ? DownloadProgress.Stage.SKIPPED : DownloadProgress.Stage.COMPLETED,
                    already ? ("Ja baixado: " + dest.getFileName()) : ("Concluido: " + dest.getFileName())));
            return;
        }

        if (YtDlpOutputParser.isPostProcessingLine(line)) {
            listener.onProgress(new DownloadProgress("", currentItem[0], currentItem[1], -1, 0, 0, 0, 0,
                    DownloadProgress.Stage.POST_PROCESSING, line));
            return;
        }

        if (YtDlpOutputParser.isErrorLine(line)) {
            listener.onProgress(new DownloadProgress("", currentItem[0], currentItem[1], -1, 0, 0, 0, 0,
                    DownloadProgress.Stage.FAILED, line));
            return;
        }

        if (line != null && line.startsWith("[download] Downloading item")) {
            return; // already handled
        }
        if (line != null && line.startsWith("[" ) && !line.contains("% of ") && !line.startsWith("[download] Destination:")) {
            listener.onProgress(new DownloadProgress("", currentItem[0], currentItem[1], -1, 0, 0, 0, 0,
                    DownloadProgress.Stage.DOWNLOADING, line));
        }
    }

    private static String friendlyName(Path path) {
        if (path == null || path.getFileName() == null) {
            return "";
        }
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    // ------------------------------------------------------------ resultados ----

    private List<DownloadResult> collectResults(Set<Path> destinations, Path outputDirectory,
                                                Instant startedAt, MediaType mediaType) {
        List<DownloadResult> results = new ArrayList<>();
        for (Path destination : destinations) {
            if (Files.isRegularFile(destination) && isMediaOfType(destination, mediaType)) {
                results.add(toResult(destination, mediaType));
            }
        }
        if (results.isEmpty()) {
            for (Path file : findRecentMediaFiles(outputDirectory, startedAt, mediaType)) {
                results.add(toResult(file, mediaType));
            }
        }
        return results;
    }

    private List<Path> findRecentMediaFiles(Path directory, Instant since, MediaType mediaType) {
        List<Path> found = new ArrayList<>();
        Instant threshold = since.minusSeconds(5);
        try (Stream<Path> stream = Files.walk(directory, 2)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> isMediaOfType(path, mediaType))
                    .filter(path -> lastModified(path).isAfter(threshold))
                    .sorted((a, b) -> lastModified(b).compareTo(lastModified(a)))
                    .limit(MAX_FALLBACK_SCAN)
                    .forEach(found::add);
        } catch (IOException ex) {
            log.warn("Nao foi possivel varrer a pasta de destino: {}", ex.getMessage());
        }
        return found;
    }

    private static Instant lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toInstant();
        } catch (IOException ex) {
            return Instant.EPOCH;
        }
    }

    private static boolean isMediaOfType(Path file, MediaType mediaType) {
        return mediaType.matchesExtension(extensionOf(file.getFileName().toString()));
    }

    private static DownloadResult toResult(Path file, MediaType mediaType) {
        String fileName = file.getFileName().toString();
        String base = stripExtension(fileName);

        Matcher matcher = ID_PATTERN.matcher(base);
        String videoId = "";
        String title = base;
        if (matcher.find()) {
            videoId = matcher.group(1);
            String withoutId = base.substring(0, matcher.start()).trim();
            if (!withoutId.isEmpty()) {
                title = withoutId;
            }
        }
        return new DownloadResult(videoId, title, mediaType, file, findArtwork(file),
                Duration.ZERO, true, "");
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

    private static String joinPlaylistItems(List<Integer> indexes) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < indexes.size(); i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(indexes.get(i));
        }
        return text.toString();
    }
}
