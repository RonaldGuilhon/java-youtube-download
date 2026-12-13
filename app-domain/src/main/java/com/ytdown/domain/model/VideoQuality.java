package com.ytdown.domain.model;

/** Qualidade maxima desejada no download de video. */
public enum VideoQuality {

    BEST(0, "Melhor disponivel"),
    P2160(2160, "2160p (4K)"),
    P1440(1440, "1440p (2K)"),
    P1080(1080, "1080p (Full HD)"),
    P720(720, "720p (HD)"),
    P480(480, "480p"),
    P360(360, "360p");

    private final int height;
    private final String label;

    VideoQuality(int height, String label) {
        this.height = height;
        this.label = label;
    }

    public int height() {
        return height;
    }

    public String label() {
        return label;
    }

    public boolean isBest() {
        return height <= 0;
    }

    /**
     * Expressao de selecao de formato aceita pelo yt-dlp.
     * Quando existe limite de altura, o ultimo fallback garante que algo seja baixado
     * mesmo que o video nao possua a resolucao pedida.
     */
    public String formatSelector() {
        // Prefere H.264 (avc1) + AAC (mp4a) porque o JavaFX Media (Java 8)
        // nao reproduz VP9/Opus dentro de MP4. Fallbacks mantem o download funcionando.
        if (isBest()) {
            return "bv*[vcodec^=avc1]+ba[acodec^=mp4a]/b[ext=mp4][vcodec^=avc1]/bv*+ba/b";
        }
        return "bv*[height<=" + height + "][vcodec^=avc1]+ba[acodec^=mp4a]"
                + "/b[height<=" + height + "][ext=mp4][vcodec^=avc1]"
                + "/bv*[height<=" + height + "]+ba/b[height<=" + height + "]/b";
    }

    @Override
    public String toString() {
        return label;
    }
}
