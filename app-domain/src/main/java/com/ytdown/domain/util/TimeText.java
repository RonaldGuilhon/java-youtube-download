package com.ytdown.domain.util;

import java.time.Duration;

/** Formatacao de duracoes para exibicao (mm:ss ou h:mm:ss). */
public final class TimeText {

    private TimeText() {
    }

    public static String format(Duration duration) {
        if (duration == null || duration.isNegative()) {
            return "--:--";
        }
        long totalSeconds = duration.getSeconds();
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format("%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format("%d:%02d", minutes, seconds);
    }

    public static String formatSeconds(double seconds) {
        if (seconds < 0 || Double.isNaN(seconds)) {
            return "--:--";
        }
        return format(Duration.ofMillis((long) (seconds * 1000)));
    }

    public static String formatBytes(long bytes) {
        if (bytes <= 0) {
            return "-";
        }
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        double value = bytes;
        int unit = 0;
        while (value >= 1024 && unit < units.length - 1) {
            value /= 1024;
            unit++;
        }
        return String.format("%.1f %s", value, units[unit]);
    }

    public static String formatSpeed(double bytesPerSecond) {
        if (bytesPerSecond <= 0 || Double.isNaN(bytesPerSecond)) {
            return "-";
        }
        return formatBytes((long) bytesPerSecond) + "/s";
    }
}
