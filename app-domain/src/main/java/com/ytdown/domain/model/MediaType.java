package com.ytdown.domain.model;

/** Tipo de midia que pode ser baixado. */
public enum MediaType {

    VIDEO("Video"),
    AUDIO("Audio");

    private final String label;

    MediaType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Extensoes de arquivo consideradas deste tipo ao importar uma pasta. */
    public boolean matchesExtension(String extension) {
        String ext = extension == null ? "" : extension.toLowerCase();
        return switch (this) {
            case VIDEO -> ext.equals("mp4") || ext.equals("mkv") || ext.equals("webm") || ext.equals("mov");
            case AUDIO -> ext.equals("mp3") || ext.equals("m4a") || ext.equals("opus")
                    || ext.equals("wav") || ext.equals("aac") || ext.equals("flac");
        };
    }
}
