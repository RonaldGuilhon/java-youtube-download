package com.ytdown.desktop.ui.component;

import com.ytdown.desktop.ui.Icons;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Notificacoes nao bloqueantes (estilo toast) ancoradas no canto inferior
 * direito da janela. Substitui os dialogos modais de aviso para nao interromper
 * o fluxo do usuario.
 */
public final class Toaster {

    private static final Duration VISIBLE = Duration.seconds(3.6);
    private static final int MAX_VISIBLE = 4;

    private static VBox container;

    private Toaster() {
    }

    /** Cria a camada transparente que hospeda os toasts e a registra como destino. */
    public static StackPane createLayer() {
        container = new VBox(10);
        container.setAlignment(Pos.BOTTOM_RIGHT);
        container.setPickOnBounds(false);
        container.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        StackPane layer = new StackPane(container);
        StackPane.setAlignment(container, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(container, new Insets(0, 28, 96, 28));
        layer.setPickOnBounds(false);
        return layer;
    }

    public static void info(String message) {
        show(message, "toast-info", Icons.INFO);
    }

    public static void success(String message) {
        show(message, "toast-success", Icons.CHECK_CIRCLE);
    }

    public static void error(String message) {
        show(message, "toast-error", Icons.ERROR);
    }

    private static void show(String message, String kind, String iconPath) {
        if (message == null || message.trim().isEmpty()) {
            return;
        }
        Runnable task = () -> {
            if (container == null) {
                return;
            }
            HBox toast = buildToast(message, kind, iconPath);
            container.getChildren().add(toast);
            while (container.getChildren().size() > MAX_VISIBLE) {
                container.getChildren().remove(0);
            }
            animate(toast);
        };
        if (Platform.isFxApplicationThread()) {
            task.run();
        } else {
            Platform.runLater(task);
        }
    }

    private static HBox buildToast(String message, String kind, String iconPath) {
        Region icon = Icons.of(iconPath, 18, "toast-icon");
        Label label = new Label(message);
        label.getStyleClass().add("toast-text");
        label.setWrapText(true);
        label.setMaxWidth(320);

        HBox toast = new HBox(10, icon, label);
        toast.setAlignment(Pos.CENTER_LEFT);
        toast.setPadding(new Insets(12, 16, 12, 16));
        toast.setMaxWidth(360);
        toast.getStyleClass().addAll("toast", kind);
        toast.setOnMouseClicked(event -> container.getChildren().remove(toast));
        return toast;
    }

    private static void animate(Node toast) {
        toast.setOpacity(0);
        toast.setTranslateX(24);

        FadeTransition fadeIn = new FadeTransition(Duration.millis(180), toast);
        fadeIn.setToValue(1);
        TranslateTransition slideIn = new TranslateTransition(Duration.millis(180), toast);
        slideIn.setToX(0);
        ParallelTransition in = new ParallelTransition(fadeIn, slideIn);

        Timeline wait = new Timeline(new KeyFrame(VISIBLE));
        wait.setOnFinished(event -> dismiss(toast));
        wait.play();

        in.play();
    }

    private static void dismiss(Node toast) {
        FadeTransition fadeOut = new FadeTransition(Duration.millis(220), toast);
        fadeOut.setToValue(0);
        fadeOut.setOnFinished(event -> container.getChildren().remove(toast));
        fadeOut.play();
    }
}
