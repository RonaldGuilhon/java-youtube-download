package com.ytdown.domain.port;

import com.ytdown.domain.model.DownloadRequest;
import com.ytdown.domain.model.DownloadResult;

import java.util.List;

/**
 * Motor de download de midia.
 * <p>Implementacoes devem ser seguras para uso a partir de uma thread de fundo.
 */
public interface MediaDownloader extends AutoCloseable {

    /**
     * Baixa a midia descrita pelo pedido.
     *
     * @return resultados dos itens gerados (um unico item quando a url nao e playlist)
     */
    List<DownloadResult> download(DownloadRequest request, ProgressListener listener);

    /** Cancela o download em andamento, se houver. */
    void cancel();

    /** @return true enquanto um download estiver em execucao. */
    boolean isBusy();

    @Override
    void close();
}
