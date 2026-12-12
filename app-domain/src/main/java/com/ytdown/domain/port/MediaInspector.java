package com.ytdown.domain.port;

import com.ytdown.domain.model.MediaInspection;
import com.ytdown.domain.model.PlaylistMetadata;

/**
 * Le os metadados de uma URL do YouTube antes do download
 * (titulo, canal, duracao, miniatura e itens da playlist).
 */
public interface MediaInspector {

    /**
     * Detecta automaticamente se a URL e um video unico ou uma playlist.
     *
     * @param url url de um video ou de uma playlist
     * @return inspecao contendo o video unico ou a playlist
     * @throws com.ytdown.domain.exception.DownloadException quando a URL e invalida ou inacessivel
     */
    MediaInspection inspect(String url);

    /**
     * Forca a leitura da URL como playlist (util quando a URL aponta para
     * um video que pertence a uma lista).
     *
     * @throws com.ytdown.domain.exception.DownloadException quando indisponivel
     */
    PlaylistMetadata inspectPlaylist(String url);
}
