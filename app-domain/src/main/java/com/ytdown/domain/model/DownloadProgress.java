package com.ytdown.domain.model;

/**
 * Evento de progresso emitido durante o download.
 */
public final class DownloadProgress {

    /** Fases do download executadas pelo yt-dlp. */
    public enum Stage {
        STARTING,
        DOWNLOADING,
        POST_PROCESSING,
        COMPLETED,
        SKIPPED,
        FAILED
    }

    private final String itemTitle;
    private final int itemIndex;
    private final int itemCount;
    private final double percentage;
    private final long downloadedBytes;
    private final long totalBytes;
    private final double speedBytesPerSecond;
    private final long etaSeconds;
    private final Stage stage;
    private final String message;

    public DownloadProgress(String itemTitle,
                            int itemIndex,
                            int itemCount,
                            double percentage,
                            long downloadedBytes,
                            long totalBytes,
                            double speedBytesPerSecond,
                            long etaSeconds,
                            Stage stage,
                            String message) {
        this.itemTitle = itemTitle == null ? "" : itemTitle;
        this.itemIndex = itemIndex;
        this.itemCount = itemCount;
        this.percentage = percentage;
        this.downloadedBytes = downloadedBytes;
        this.totalBytes = totalBytes;
        this.speedBytesPerSecond = speedBytesPerSecond;
        this.etaSeconds = etaSeconds;
        this.stage = stage;
        this.message = message == null ? "" : message;
    }

    public static DownloadProgress starting(String url) {
        return new DownloadProgress("", 0, 0, -1, 0, 0, 0, 0, Stage.STARTING, "Iniciando: " + url);
    }

    public static DownloadProgress message(Stage stage, String message) {
        return new DownloadProgress("", 0, 0, -1, 0, 0, 0, 0, stage, message);
    }

    public boolean hasKnownPercentage() {
        return percentage >= 0;
    }

    public String itemTitle() { return itemTitle; }
    public int itemIndex() { return itemIndex; }
    public int itemCount() { return itemCount; }
    public double percentage() { return percentage; }
    public long downloadedBytes() { return downloadedBytes; }
    public long totalBytes() { return totalBytes; }
    public double speedBytesPerSecond() { return speedBytesPerSecond; }
    public long etaSeconds() { return etaSeconds; }
    public Stage stage() { return stage; }
    public String message() { return message; }
}
