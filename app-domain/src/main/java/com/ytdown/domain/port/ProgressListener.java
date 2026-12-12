package com.ytdown.domain.port;

import com.ytdown.domain.model.DownloadProgress;

/** Recebe atualizacoes de progresso durante o download. */
@FunctionalInterface
public interface ProgressListener {

    /** Listener que ignora todos os eventos. */
    ProgressListener NOOP = progress -> {
    };

    void onProgress(DownloadProgress progress);
}
