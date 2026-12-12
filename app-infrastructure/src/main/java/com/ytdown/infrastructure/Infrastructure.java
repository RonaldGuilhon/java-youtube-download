package com.ytdown.infrastructure;

import com.ytdown.domain.port.LibraryRepository;
import com.ytdown.domain.port.MediaDownloader;
import com.ytdown.domain.port.MediaInspector;
import com.ytdown.domain.port.SettingsStore;
import com.ytdown.infrastructure.media.MediaFileScanner;
import com.ytdown.infrastructure.persistence.SqliteLibraryRepository;
import com.ytdown.infrastructure.tool.ToolResolver;
import com.ytdown.infrastructure.ytdlp.YtDlpMediaDownloader;
import com.ytdown.infrastructure.ytdlp.YtDlpMediaInspector;

import java.nio.file.Path;

/**
 * Ponto unico de montagem da infraestrutura. Faz a injecao de dependencias
 * manualmente, mantendo a camada de interface livre de detalhes de implementacao.
 */
public final class Infrastructure implements AutoCloseable {

    private final ToolResolver tools;
    private final MediaInspector inspector;
    private final MediaDownloader downloader;
    private final SqliteLibraryRepository database;
    private final MediaFileScanner scanner;

    private Infrastructure(ToolResolver tools, SqliteLibraryRepository database) {
        this.tools = tools;
        this.database = database;
        this.inspector = new YtDlpMediaInspector(tools);
        this.downloader = new YtDlpMediaDownloader(tools);
        this.scanner = new MediaFileScanner();
    }

    /**
     * Monta a infraestrutura.
     *
     * @param dataDirectory pasta de dados local (banco de dados e preferencias)
     */
    public static Infrastructure create(Path dataDirectory) {
        ToolResolver tools = ToolResolver.createDefault();
        SqliteLibraryRepository database = new SqliteLibraryRepository(dataDirectory.resolve("ytdown.db"));
        return new Infrastructure(tools, database);
    }

    public ToolResolver tools() {
        return tools;
    }

    public MediaInspector inspector() {
        return inspector;
    }

    public MediaDownloader downloader() {
        return downloader;
    }

    public LibraryRepository library() {
        return database;
    }

    public SettingsStore settings() {
        return database;
    }

    public MediaFileScanner scanner() {
        return scanner;
    }

    @Override
    public void close() {
        downloader.close();
        database.close();
    }
}
