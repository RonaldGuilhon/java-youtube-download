package com.ytdown.infrastructure.ytdlp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ytdown.domain.exception.DownloadException;
import com.ytdown.domain.model.MediaInspection;
import com.ytdown.domain.model.PlaylistMetadata;
import com.ytdown.domain.model.VideoMetadata;
import com.ytdown.domain.port.MediaInspector;
import com.ytdown.infrastructure.process.CommandRunner;
import com.ytdown.infrastructure.tool.ToolResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Le metadados do YouTube usando {@code yt-dlp -J} (JSON).
 * <p>Para playlists usa {@code --flat-playlist}, que e muito mais rapido
 * porque nao extrai todos os formatos de cada video.
 */
public final class YtDlpMediaInspector implements MediaInspector {

    private static final Logger log = LoggerFactory.getLogger(YtDlpMediaInspector.class);

    private static final Duration TIMEOUT = Duration.ofMinutes(4);
    private static final int MAX_PLAYLIST_ITEMS = 1000;
    private static final String THUMBNAIL_TEMPLATE = "https://i.ytimg.com/vi/%s/mqdefault.jpg";

    private final ToolResolver tools;
    private final ObjectMapper mapper = new ObjectMapper();

    public YtDlpMediaInspector(ToolResolver tools) {
        this.tools = tools;
    }

    @Override
    public MediaInspection inspect(String url) {
        String target = normalize(url);
        String listId = extractListId(target);
        boolean mixRadio = isMixRadioListId(listId);
        boolean hasVideo = hasVideoId(target);

        // YouTube Mix/Radio (RD*) are dynamic "radio" playlists, not the user's selected playlist.
        // They often contain unrelated tracks and can look like "200 items".
        if (mixRadio) {
            if (hasVideo) {
                String videoId = extractVideoId(target);
                String videoUrl = "https://www.youtube.com/watch?v=" + videoId;
                JsonNode root = fetchJson(Collections.singletonList("--no-playlist"), videoUrl);
                return MediaInspection.ofVideo(toVideo(root, videoUrl));
            }
            // Pure mix/radio URL with no specific video: keep a small preview.
            return MediaInspection.ofPlaylist(inspectPlaylist(target, 50));
        }

        // Explicit playlist page (or list-only URL) => inspect as playlist.
        if (isPlaylistUrl(target)) {
            return MediaInspection.ofPlaylist(inspectPlaylist(target));
        }

        // watch?v=...&list=PL... (real playlist): user may want playlist; treat as playlist.
        if (!listId.isEmpty() && hasVideo) {
            return MediaInspection.ofPlaylist(inspectPlaylist(target));
        }

        JsonNode root = fetchJson(Collections.singletonList("--no-playlist"), target);
        if (isPlaylistNode(root)) {
            // Fallback only when it's clearly a playlist node and URL had no video.
            return MediaInspection.ofPlaylist(toPlaylist(root));
        }
        return MediaInspection.ofVideo(toVideo(root, target));
    }

    @Override
    public PlaylistMetadata inspectPlaylist(String url) {
        return inspectPlaylist(url, MAX_PLAYLIST_ITEMS);
    }

    private PlaylistMetadata inspectPlaylist(String url, int maxItems) {
        String target = normalize(url);
        int limit = maxItems > 0 ? maxItems : MAX_PLAYLIST_ITEMS;
        JsonNode root = fetchJson(Arrays.asList(
                "--yes-playlist",
                "--flat-playlist",
                "--playlist-end", String.valueOf(limit)), target);
        return toPlaylist(root);
    }

    // ------------------------------------------------------------- execucao ----

    private JsonNode fetchJson(List<String> extraArgs, String url) {
        List<String> command = new ArrayList<>();
        command.add(tools.requireYtDlp().toString());
        command.add("--ignore-config");
        command.add("--no-warnings");
        command.add("--dump-single-json");
        command.addAll(extraArgs);
        command.add(url);

        log.debug("Inspecionando: {}", String.join(" ", command));

        CommandRunner.Result result;
        try {
            result = CommandRunner.run(command, TIMEOUT);
        } catch (IOException ex) {
            throw new DownloadException("Nao foi possivel executar o yt-dlp: " + ex.getMessage(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new DownloadException("A inspecao da URL foi interrompida.", ex);
        }

        if (!result.isSuccess()) {
            throw new DownloadException(describeFailure(result));
        }
        String json = extractJson(result.stdout());
        if (json.trim().isEmpty()) {
            throw new DownloadException("O yt-dlp nao retornou dados para esta URL.");
        }
        try {
            return mapper.readTree(json);
        } catch (IOException ex) {
            throw new DownloadException("Resposta inesperada do yt-dlp ao ler a URL.", ex);
        }
    }

    private static String extractJson(String stdout) {
        if (stdout == null) {
            return "";
        }
        int start = stdout.indexOf('{');
        int end = stdout.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return "";
        }
        return stdout.substring(start, end + 1);
    }

    private static String describeFailure(CommandRunner.Result result) {
        String detail = result.combined();
        if (detail.trim().isEmpty()) {
            return "Falha ao ler a URL (codigo " + result.exitCode() + ").";
        }
        return detail.length() > 400 ? detail.substring(0, 400) + "..." : detail;
    }

    // -------------------------------------------------------------- parsing ----

    private PlaylistMetadata toPlaylist(JsonNode root) {
        String id = root.path("id").asText("");
        String title = root.path("title").asText("Playlist");
        String uploader = firstNonBlank(
                root.path("uploader").asText(""),
                root.path("channel").asText(""),
                root.path("uploader_id").asText(""));

        List<VideoMetadata> items = new ArrayList<>();
        JsonNode entries = root.path("entries");
        if (entries.isArray()) {
            for (JsonNode entry : entries) {
                if (entry == null || entry.isNull() || entry.isMissingNode()) {
                    continue;
                }
                JsonNode resolved = "playlist".equals(entry.path("_type").asText())
                        ? entry.path("entries") : entry;
                if (resolved.isArray()) {
                    for (JsonNode nested : resolved) {
                        items.add(toVideo(nested, ""));
                    }
                } else {
                    items.add(toVideo(entry, ""));
                }
            }
        }
        if (items.isEmpty()) {
            throw new DownloadException("A playlist não possui itens públicos acessíveis.");
        }
        return new PlaylistMetadata(id, title, uploader, items);
    }

    private VideoMetadata toVideo(JsonNode node, String fallbackUrl) {
        String id = node.path("id").asText("");
        String title = node.path("title").asText("Sem titulo");
        String uploader = firstNonBlank(
                node.path("uploader").asText(""),
                node.path("channel").asText(""),
                node.path("uploader_id").asText(""));

        String webpageUrl = firstNonBlank(
                node.path("webpage_url").asText(""),
                fallbackUrl,
                id.isEmpty() ? "" : "https://www.youtube.com/watch?v=" + id);

        long seconds = (long) node.path("duration").asDouble(0);
        return new VideoMetadata(id, title, uploader, webpageUrl, Duration.ofSeconds(seconds),
                thumbnailOf(node, id), node.path("view_count").asLong(0));
    }

    private static String thumbnailOf(JsonNode node, String id) {
        String direct = node.path("thumbnail").asText("");
        if (!direct.trim().isEmpty()) {
            return direct;
        }
        JsonNode thumbnails = node.path("thumbnails");
        if (thumbnails.isArray() && !thumbnails.isEmpty()) {
            for (int i = thumbnails.size() - 1; i >= 0; i--) {
                String url = thumbnails.get(i).path("url").asText("");
                if (!url.trim().isEmpty()) {
                    return url;
                }
            }
        }
        return id.isEmpty() ? "" : String.format(THUMBNAIL_TEMPLATE, id);
    }

    private static boolean isPlaylistNode(JsonNode root) {
        return root.has("entries")
                || "playlist".equals(root.path("_type").asText())
                || "multi_video".equals(root.path("_type").asText());
    }

    private static boolean isPlaylistUrl(String url) {
        String lower = url.toLowerCase();
        if (lower.contains("/playlist") || lower.contains("/sets/")) {
            return true;
        }
        boolean hasList = lower.contains("list=");
        boolean hasVideo = hasVideoId(url);
        return hasList && !hasVideo;
    }

    private static boolean hasVideoId(String url) {
        String lower = url == null ? "" : url.toLowerCase();
        return lower.contains("v=") || lower.contains("youtu.be/")
                || lower.contains("/shorts/") || lower.contains("/live/") || lower.contains("/embed/");
    }

    private static boolean isMixRadioListId(String listId) {
        if (listId == null) {
            return false;
        }
        String upper = listId.trim().toUpperCase();
        // RD* = YouTube radio/mix/autoplay mixes (dynamic, not user's fixed playlist)
        return upper.startsWith("RD");
    }

    private static String extractListId(String url) {
        if (url == null) {
            return "";
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[?&]list=([^&]+)").matcher(url);
        if (m.find()) {
            try {
                return java.net.URLDecoder.decode(m.group(1), "UTF-8");
            } catch (Exception ignored) {
                return m.group(1);
            }
        }
        return "";
    }

    private static String extractVideoId(String url) {
        if (url == null) {
            return "";
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[?&]v=([^&]+)").matcher(url);
        if (m.find()) {
            return m.group(1);
        }
        java.util.regex.Matcher shortLink = java.util.regex.Pattern.compile("youtu\\.be/([^?&/]+)").matcher(url);
        if (shortLink.find()) {
            return shortLink.group(1);
        }
        java.util.regex.Matcher shorts = java.util.regex.Pattern.compile("/shorts/([^?&/]+)").matcher(url);
        if (shorts.find()) {
            return shorts.group(1);
        }
        return "";
    }

    private static String normalize(String url) {
        String value = url == null ? "" : url.trim().replace("\"", "");
        if (value.isEmpty()) {
            throw new DownloadException("Informe uma URL do YouTube.");
        }
        if (value.startsWith("http://") || value.startsWith("https://")) {
            return value;
        }
        if (value.matches("[A-Za-z0-9_-]{11}")) {
            return "https://www.youtube.com/watch?v=" + value;
        }
        return "https://" + value;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return "";
    }
}
