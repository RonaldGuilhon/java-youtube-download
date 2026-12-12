package com.ytdown.domain.model;

/**
 * Evento de progresso emitido durante o download.
 *
 * @param itemTitle   titulo do item em processamento (pode ser vazio)
 * @param itemIndex   posicao do item na playlist, comecando em 1 (0 = desconhecida)
 * @param itemCount   total de itens da playlist (0 = desconhecido)
 * @param percentage  percentual concluido do item atual (0..100, -1 = desconhecido)
 * @param downloadedBytes bytes ja baixados
 * @param totalBytes  tamanho total em bytes (0 = desconhecido)
 * @param speedBytesPerSecond velocidade atual
 * @param etaSeconds  tempo estimado restante em segundos (0 = desconhecido)
 * @param stage       fase atual do processamento
 * @param message     mensagem bruta/legivel para o log
 */
public record DownloadProgress(
        String itemTitle,
        int itemIndex,
        int itemCount,
        double percentage,
        long downloadedBytes,
        long totalBytes,
        double speedBytesPerSecond,
        long etaSeconds,
        Stage stage,
        String message
) {

    /** Fases do download executadas pelo yt-dlp. */
    public enum Stage {
        STARTING,
        DOWNLOADING,
        POST_PROCESSING,
        COMPLETED,
        SKIPPED,
        FAILED
    }

    public DownloadProgress {
        itemTitle = itemTitle == null ? "" : itemTitle;
        message = message == null ? "" : message;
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
}
