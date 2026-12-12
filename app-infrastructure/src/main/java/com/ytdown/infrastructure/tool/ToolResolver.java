package com.ytdown.infrastructure.tool;

import com.ytdown.domain.exception.ToolNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Localiza os executaveis externos (yt-dlp e ffmpeg).
 * <p>Ordem de busca:
 * <ol>
 *     <li>propriedade de sistema {@code ytdown.tools.dir}</li>
 *     <li>variavel de ambiente {@code YTDOWN_TOOLS_DIR}</li>
 *     <li>pastas {@code .tools/bin}, {@code .tools} e {@code tools} a partir do
 *         diretorio atual e ate 3 niveis acima (cobre execucao a partir da raiz do projeto
 *         ou de dentro de um modulo)</li>
 *     <li>{@code PATH} do sistema</li>
 * </ol>
 */
public final class ToolResolver {

    private static final Logger log = LoggerFactory.getLogger(ToolResolver.class);
    private static final boolean WINDOWS = System.getProperty("os.name", "")
            .toLowerCase().contains("win");

    private static final String YT_DLP = "yt-dlp";
    private static final String FFMPEG = "ffmpeg";

    private final Path toolsDirectory;
    private final Path ytDlp;
    private final Path ffmpeg;

    private ToolResolver(Path toolsDirectory, Path ytDlp, Path ffmpeg) {
        this.toolsDirectory = toolsDirectory;
        this.ytDlp = ytDlp;
        this.ffmpeg = ffmpeg;
    }

    public static ToolResolver createDefault() {
        for (Path directory : searchDirectories()) {
            Path ytDlp = findInDirectory(directory, YT_DLP);
            if (ytDlp != null) {
                Path ffmpeg = findInDirectory(directory, FFMPEG);
                log.debug("Ferramentas encontradas em {}", directory);
                return new ToolResolver(directory, ytDlp, ffmpeg);
            }
        }

        Path fromPath = findOnPath(YT_DLP);
        ToolResolver resolver = new ToolResolver(null, fromPath, findOnPath(FFMPEG));
        if (fromPath != null) {
            log.debug("yt-dlp localizado no PATH: {}", fromPath);
        }
        return resolver;
    }

    private static Set<Path> searchDirectories() {
        Set<Path> directories = new LinkedHashSet<>();

        addIfPresent(directories, System.getProperty("ytdown.tools.dir"));
        addIfPresent(directories, System.getenv("YTDOWN_TOOLS_DIR"));

        Path base = Paths.get("").toAbsolutePath();
        for (int level = 0; level < 4 && base != null; level++) {
            directories.add(base.resolve(".tools").resolve("bin"));
            directories.add(base.resolve(".tools"));
            directories.add(base.resolve("tools"));
            directories.add(base.resolve("resources"));
            base = base.getParent();
        }
        return directories;
    }

    private static void addIfPresent(Set<Path> target, String value) {
        if (value != null && !value.trim().isEmpty()) {
            target.add(Paths.get(value.trim()).toAbsolutePath());
        }
    }

    private static Path findInDirectory(Path directory, String baseName) {
        if (directory == null || !Files.isDirectory(directory)) {
            return null;
        }
        for (String name : executableNames(baseName)) {
            Path candidate = directory.resolve(name);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static List<String> executableNames(String baseName) {
        if (!WINDOWS) {
            return Collections.singletonList(baseName);
        }
        return Arrays.asList(baseName + ".exe", baseName + ".cmd", baseName + ".bat", baseName);
    }

    private static Path findOnPath(String baseName) {
        String path = System.getenv("PATH");
        if (path == null || path.trim().isEmpty()) {
            return null;
        }
        List<Path> candidates = new ArrayList<>();
        for (String entry : path.split(File.pathSeparator)) {
            if (!entry.trim().isEmpty()) {
                candidates.add(Paths.get(entry));
            }
        }
        for (Path directory : candidates) {
            Path found = findInDirectory(directory, baseName);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** @throws ToolNotFoundException quando o yt-dlp nao esta disponivel. */
    public Path requireYtDlp() {
        if (ytDlp == null) {
            throw new ToolNotFoundException("yt-dlp",
                    "yt-dlp nao foi encontrado. Execute scripts/bootstrap.ps1 ou instale o yt-dlp.");
        }
        return ytDlp;
    }

    public Optional<Path> ffmpeg() {
        return Optional.ofNullable(ffmpeg);
    }

    /** @return diretorio que contem o ffmpeg, usado em {@code --ffmpeg-location}. */
    public Optional<Path> ffmpegDirectory() {
        return ffmpeg().map(Path::getParent);
    }

    public boolean isFfmpegAvailable() {
        return ffmpeg != null;
    }

    public boolean isReady() {
        return ytDlp != null;
    }

    public Optional<Path> toolsDirectory() {
        return Optional.ofNullable(toolsDirectory);
    }

    /** Texto para exibir na interface quando algo estiver faltando. */
    public String diagnostic() {
        StringBuilder text = new StringBuilder();
        text.append(ytDlp != null ? "yt-dlp: OK" : "yt-dlp: NAO ENCONTRADO");
        text.append(" | ");
        text.append(ffmpeg != null ? "ffmpeg: OK" : "ffmpeg: NAO ENCONTRADO");
        return text.toString();
    }
}
