package com.ytdown.desktop;

import javafx.application.Application;

/**
 * Ponto de entrada.
 * <p>A classe de entrada nao pode estender {@link Application} quando o JavaFX e carregado
 * pelo classpath (sem module-path): nesse cenario a JVM recusa a execucao com a mensagem
 * "JavaFX runtime components are missing". Delegar o inicio para {@link Application#launch}
 * a partir de uma classe comum resolve o problema e permite rodar com o JDK 21 portatil.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(YtDownloadApp.class, args);
    }
}
