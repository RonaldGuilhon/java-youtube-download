package com.ytdown.domain.model;

/** Formato de saida quando o download e apenas de audio. */
public enum AudioFormat {

    MP3("mp3", "MP3", "Compativel com qualquer tocador"),
    M4A("m4a", "M4A (AAC)", "Melhor relacao qualidade/tamanho"),
    OPUS("opus", "Opus", "Menor arquivo, qualidade alta"),
    WAV("wav", "WAV", "Sem compressao, arquivo grande");

    private final String extension;
    private final String label;
    private final String description;

    AudioFormat(String extension, String label, String description) {
        this.extension = extension;
        this.label = label;
        this.description = description;
    }

    public String extension() {
        return extension;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    /** Formatos que o JavaFX MediaPlayer consegue reproduzir nativamente. */
    public boolean playableInApp() {
        return this == MP3 || this == M4A || this == WAV;
    }

    @Override
    public String toString() {
        return label;
    }
}
