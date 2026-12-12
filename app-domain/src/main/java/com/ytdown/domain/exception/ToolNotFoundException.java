package com.ytdown.domain.exception;

/** Ferramenta externa (yt-dlp ou ffmpeg) nao localizada no sistema. */
public class ToolNotFoundException extends DownloadException {

    private final String toolName;

    public ToolNotFoundException(String toolName, String message) {
        super(message);
        this.toolName = toolName;
    }

    public String toolName() {
        return toolName;
    }
}
