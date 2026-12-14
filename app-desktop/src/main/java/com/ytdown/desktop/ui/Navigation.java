package com.ytdown.desktop.ui;

/** Abas disponiveis na barra lateral. */
public enum Navigation {

    HOME("Inicio", Icons.HOME),
    DOWNLOAD("Baixar", Icons.DOWNLOAD),
    LIBRARY("Biblioteca", Icons.LIBRARY),
    PLAYER("Player", Icons.MUSIC),
    PLAYLISTS("Playlists", Icons.PLAYLIST),
    SETTINGS("Configuracoes", Icons.SETTINGS);

    private final String label;
    private final String icon;

    Navigation(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    public String label() {
        return label;
    }

    public String icon() {
        return icon;
    }
}
