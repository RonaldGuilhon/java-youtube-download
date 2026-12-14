package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.ArtworkView;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.Navigation;
import com.ytdown.desktop.ui.component.TrackCell;
import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.MediaType;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ListView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.MediaView;
import javafx.stage.Stage;

import java.util.function.Consumer;

/**
 * Aba do player: palco de midia (video ou capa), informacoes da faixa atual e
 * a fila de reproducao. Os controles e o progresso ficam na barra fixa inferior.
 */
public final class PlayerView extends BorderPane {

    private final PlaybackService playback;
    private final Consumer<Navigation> navigator;
    private final Consumer<Boolean> cinemaToggle;
    private javafx.geometry.Rectangle2D windowedBounds;
    private VBox stageColumn;
    private VBox queuePanel;
    private Region infoBox;
    private boolean cinema;

    private final ArtworkView artwork = new ArtworkView(300, 18);
    private final MediaView mediaView = new MediaView();
    private final StackPane stage = new StackPane();
    private final Button fullscreenButton = new Button();

    private final Label titleLabel = new Label("Nada tocando");
    private final Label artistLabel = new Label("Escolha uma faixa na biblioteca");
    private final Label badgeLabel = new Label();
    private final Label queueLabel = new Label("Fila vazia");
    private final Label noticeLabel = new Label();

    private final ObservableList<MediaTrack> queueItems = FXCollections.observableArrayList();
    private final ListView<MediaTrack> queueView = new ListView<>(queueItems);

    public PlayerView(AppContext context, Consumer<Navigation> navigator, Consumer<Boolean> cinemaToggle) {
        this.playback = context.player();
        this.navigator = navigator;
        this.cinemaToggle = cinemaToggle;
        getStyleClass().add("page");
        setCenter(buildStageColumn());
        setRight(buildQueue());
        wire();
        sceneProperty().addListener((obs, oldScene, scene) -> {
            if (scene != null && scene.getWindow() instanceof Stage) {
                Stage window = (Stage) scene.getWindow();
                window.fullScreenProperty().addListener((o, was, now) -> {
                    if (!now) {
                        if (cinema) {
                            setCinema(false);
                        }
                        if (windowedBounds != null) {
                            javafx.application.Platform.runLater(() -> {
                                restoreWindowBounds(window);
                                windowedBounds = null;
                            });
                        }
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- layout ----

    private Region buildStageColumn() {
        buildStage();
        infoBox = infoRow();

        stageColumn = new VBox(16, stage, noticeLabel, infoBox);
        stageColumn.setPadding(new Insets(28, 24, 24, 24));
        stageColumn.setMinWidth(0);
        stageColumn.setMaxWidth(Double.MAX_VALUE);
        VBox.setVgrow(stage, Priority.ALWAYS);
        return stageColumn;
    }

    private void buildStage() {
        artwork.getStyleClass().add("stage-artwork");

        mediaView.setPreserveRatio(true);
        mediaView.fitWidthProperty().bind(Bindings.max(0, stage.widthProperty().subtract(48)));
        mediaView.fitHeightProperty().bind(Bindings.min(
                mediaView.fitWidthProperty().multiply(9.0 / 16.0),
                Bindings.max(0, stage.heightProperty().subtract(32))));
        mediaView.setVisible(false);
        mediaView.setManaged(false);
        mediaView.mediaPlayerProperty().bind(playback.mediaPlayerProperty());

        fullscreenButton.setGraphic(Icons.of(Icons.FULLSCREEN, 16, "transport-icon"));
        fullscreenButton.getStyleClass().addAll("icon-button", "fullscreen-button");
        fullscreenButton.setTooltip(new Tooltip("Tela cheia"));
        fullscreenButton.setOnAction(event -> showFullscreenMenu());
        fullscreenButton.setVisible(false);
        fullscreenButton.setManaged(false);
        StackPane.setAlignment(fullscreenButton, Pos.TOP_RIGHT);
        StackPane.setMargin(fullscreenButton, new Insets(8));

        stage.getChildren().addAll(artwork, mediaView, fullscreenButton);
        stage.getStyleClass().add("player-stage");
        // Minimo horizontal zero: o MediaView em modo cinema nao pode "vazar"
        // a largura da tela quando a janela volta ao tamanho normal.
        stage.setMinWidth(0);
        stage.setMinHeight(220);
        stage.setMaxWidth(Double.MAX_VALUE);
    }

    private Region infoRow() {
        titleLabel.getStyleClass().add("hero-title");
        artistLabel.getStyleClass().add("hero-artist");
        queueLabel.getStyleClass().add("hero-queue");
        badgeLabel.getStyleClass().add("player-badge");
        badgeLabel.setVisible(false);
        badgeLabel.setManaged(false);
        titleLabel.setWrapText(true);

        VBox text = new VBox(4, titleLabel, artistLabel, queueLabel);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(12, text, badgeLabel);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private Region buildQueue() {
        Label header = new Label("Fila de reproducao");
        header.getStyleClass().add("section-title");
        Label count = new Label();
        count.getStyleClass().add("queue-count");
        count.textProperty().bind(Bindings.size(queueItems).asString("%d faixa(s)"));
        HBox headerRow = new HBox(8, header, count);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        queueView.getStyleClass().add("track-list");
        queueView.setPlaceholder(queueEmptyState());
        queueView.setCellFactory(view -> new TrackCell(playback, false, true, this::playQueueItem));

        VBox box = new VBox(12, headerRow, queueView);
        VBox.setVgrow(queueView, Priority.ALWAYS);
        box.setPadding(new Insets(28, 24, 24, 8));
        box.setMinWidth(300);
        box.setPrefWidth(340);
        box.getStyleClass().add("queue-panel");
        queuePanel = box;
        return box;
    }

    // ------------------------------------------------------------- comportamento ----

    private void wire() {
        noticeLabel.getStyleClass().add("player-notice");
        noticeLabel.setWrapText(true);
        noticeLabel.setVisible(false);
        noticeLabel.setManaged(false);
        playback.lastNoticeProperty().addListener((obs, old, now) -> {
            boolean show = now != null && !now.trim().isEmpty();
            noticeLabel.setText(show ? now : "");
            noticeLabel.setVisible(show);
            noticeLabel.setManaged(show);
        });

        playback.currentTrackProperty().addListener((obs, old, now) -> refreshTrack(now));
        playback.queueVersionProperty().addListener((obs, old, now) -> refreshQueue());

        refreshTrack(playback.currentTrackProperty().get());
        refreshQueue();
    }

    private Region queueEmptyState() {
        Region icon = Icons.of(Icons.QUEUE, 32, "empty-icon");
        Label title = new Label("A fila esta vazia");
        title.getStyleClass().add("empty-title");
        Label subtitle = new Label("Escolha uma faixa na biblioteca para comecar.");
        subtitle.getStyleClass().add("empty-subtitle");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(240);
        Button action = new Button("Ir para a Biblioteca");
        action.setGraphic(Icons.of(Icons.LIBRARY, 16, "button-icon"));
        action.getStyleClass().add("primary-button");
        action.setOnAction(event -> {
            if (navigator != null) {
                navigator.accept(Navigation.LIBRARY);
            }
        });
        VBox box = new VBox(12, icon, title, subtitle, action);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("empty-state");
        return box;
    }

    /** Recarrega a fila a partir do servico de reproducao. */
    public void refreshQueue() {
        queueItems.setAll(playback.queue());
        queueLabel.setText(playback.queueLabel());
    }

    private void refreshTrack(MediaTrack track) {
        refreshQueue();
        if (track == null) {
            titleLabel.setText("Nada tocando");
            artistLabel.setText("Escolha uma faixa na biblioteca");
            badgeLabel.setVisible(false);
            badgeLabel.setManaged(false);
            artwork.setArtwork(null);
            setVideoMode(false);
            return;
        }
        titleLabel.setText(track.title());
        artistLabel.setText(track.artist());
        artwork.setArtwork(track.artworkPath());
        boolean video = track.mediaType() == MediaType.VIDEO;
        badgeLabel.setText(video ? "VIDEO" : "AUDIO");
        badgeLabel.getStyleClass().removeAll("player-badge-video", "player-badge-audio");
        badgeLabel.getStyleClass().add(video ? "player-badge-video" : "player-badge-audio");
        badgeLabel.setVisible(true);
        badgeLabel.setManaged(true);
        setVideoMode(video);
    }

    private void setVideoMode(boolean video) {
        mediaView.setVisible(video);
        mediaView.setManaged(video);
        artwork.setVisible(!video);
        artwork.setManaged(!video);
        fullscreenButton.setVisible(video);
        fullscreenButton.setManaged(video);
    }

    private void showFullscreenMenu() {
        ContextMenu menu = new ContextMenu();
        boolean fullscreen = getScene() != null && getScene().getWindow() instanceof Stage
                && ((Stage) getScene().getWindow()).isFullScreen();
        MenuItem appItem = new MenuItem(fullscreen
                ? "Sair da tela cheia do aplicativo"
                : "Tela cheia do aplicativo (F11)");
        appItem.setOnAction(event -> toggleFullscreen());
        MenuItem cinemaItem = new MenuItem(cinema
                ? "Sair do modo cinema"
                : "Modo cinema (somente o player)");
        cinemaItem.setOnAction(event -> setCinema(!cinema));
        menu.getItems().addAll(appItem, cinemaItem);
        menu.show(fullscreenButton, Side.BOTTOM, 0, 0);
    }

    /** Modo cinema: esconde a fila e o menu lateral, mantendo o player em destaque. */
    public void setCinema(boolean enabled) {
        cinema = enabled;
        if (queuePanel != null) {
            queuePanel.setVisible(!enabled);
            queuePanel.setManaged(!enabled);
        }
        if (infoBox != null) {
            infoBox.setVisible(!enabled);
            infoBox.setManaged(!enabled);
        }
        if (stageColumn != null) {
            stageColumn.setPadding(enabled ? new Insets(8) : new Insets(28, 24, 24, 24));
        }
        requestLayout();
        if (stageColumn != null) {
            stageColumn.requestLayout();
        }
        if (stage != null) {
            stage.requestLayout();
        }
        // No modo cinema o botao precisa continuar acessivel para permitir sair,
        // inclusive quando a midia e apenas audio.
        fullscreenButton.setVisible(enabled || mediaView.isVisible());
        fullscreenButton.setManaged(enabled || mediaView.isVisible());
        if (cinemaToggle != null) {
            cinemaToggle.accept(Boolean.valueOf(enabled));
        }
    }

    private void toggleFullscreen() {
        if (getScene() == null || !(getScene().getWindow() instanceof Stage)) {
            return;
        }
        Stage window = (Stage) getScene().getWindow();
        if (!window.isFullScreen()) {
            windowedBounds = new javafx.geometry.Rectangle2D(
                    window.getX(), window.getY(), window.getWidth(), window.getHeight());
            window.setFullScreenExitHint("");
            window.setFullScreen(true);
            return;
        }
        window.setFullScreen(false);
        javafx.application.Platform.runLater(() -> restoreWindowBounds(window));
    }

    private void restoreWindowBounds(Stage window) {
        javafx.geometry.Rectangle2D target = windowedBounds;
        if (target == null) {
            javafx.stage.Screen screen = javafx.stage.Screen
                    .getScreensForRectangle(window.getX(), window.getY(), window.getWidth(), window.getHeight())
                    .stream().findFirst().orElse(javafx.stage.Screen.getPrimary());
            javafx.geometry.Rectangle2D area = screen.getVisualBounds();
            double width = Math.min(window.getWidth(), area.getWidth());
            double height = Math.min(window.getHeight(), area.getHeight());
            target = new javafx.geometry.Rectangle2D(
                    Math.max(area.getMinX(), Math.min(window.getX(), area.getMaxX() - width)),
                    Math.max(area.getMinY(), Math.min(window.getY(), area.getMaxY() - height)),
                    width, height);
        }
        window.setX(target.getMinX());
        window.setY(target.getMinY());
        window.setWidth(target.getWidth());
        window.setHeight(target.getHeight());
    }

    private void playQueueItem(MediaTrack track) {
        int index = queueItems.indexOf(track);
        if (index >= 0) {
            playback.playIndex(index);
        }
    }
}
