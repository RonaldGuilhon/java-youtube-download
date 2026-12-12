package com.ytdown.desktop.util;

import com.ytdown.domain.util.TimeText;

import java.time.Duration;

/**
 * Ponte para {@link TimeText} na camada de interface, evitando que as views
 * dependam diretamente do pacote de utilitarios do dominio.
 */
public final class TimeTextProxy {

    private TimeTextProxy() {
    }

    public static String format(Duration duration) {
        return TimeText.format(duration);
    }

    public static String formatSeconds(double seconds) {
        return TimeText.formatSeconds(seconds);
    }

    public static String formatBytes(long bytes) {
        return TimeText.formatBytes(bytes);
    }

    public static String formatSpeed(double bytesPerSecond) {
        return TimeText.formatSpeed(bytesPerSecond);
    }
}
