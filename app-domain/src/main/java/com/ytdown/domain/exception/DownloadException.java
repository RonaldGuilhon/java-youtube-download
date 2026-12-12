package com.ytdown.domain.exception;

/** Falha durante a inspecao de uma URL ou o download de uma midia. */
public class DownloadException extends RuntimeException {

    public DownloadException(String message) {
        super(message);
    }

    public DownloadException(String message, Throwable cause) {
        super(message, cause);
    }
}
