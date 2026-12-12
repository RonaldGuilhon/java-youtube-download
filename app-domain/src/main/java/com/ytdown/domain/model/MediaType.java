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
        if (this == VIDEO) {
            return "mp4".equals(ext) || "mkv".equals(ext) || "webm".equals(ext) || "mov".equals(ext);
        }
        return "mp3".equals(ext) || "m4a".equals(ext) || "opus".equals(ext)
                || "wav".equals(ext) || "aac".equals(ext) || "flac".equals(ext);
    }
}
