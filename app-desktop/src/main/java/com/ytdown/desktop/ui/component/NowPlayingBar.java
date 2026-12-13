package com.ytdown.desktop.ui.component;

import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.ArtworkView;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.util.TimeTextProxy;
import com.ytdown.domain.model.MediaTrack;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Barra fixa de reprodução (estilo Spotify) exibida no rodapé da janela.
 * <p>Mostra a faixa atual, controles de transporte, barra de progresso e volume.
 */
public final class NowPlayingBar extends BorderPane {

    private final PlaybackService playback;
    private final Runnable onOpenPlayer;

    private final ArtworkView artwork = new ArtworkView(56, 6);
    private final Label titleLabel = new Label("Nada tocando");
    private final Label artistLabel = new Label("Escolha uma faixa na biblioteca");

    private final Button previousButton = new Button();
    private final Button playButton = new Button();
    private final Button nextButton = new Button();
    private final Button shuffleButton = new Button();
    private final Button repeatButton = new Button();
    private final Region playIcon = Icons.of(Icons.PLAY, 20, "transport-icon");
    private final Region pauseIcon = Icons.of(Icons.PAUSE, 20, "transport-icon");
    private final Region repeatOneIcon = Icons.of(Icons.REPEAT_ONE, 16, "transport-icon");
    private final Region repeatIcon = Icons.of(Icons.REPEAT, 16, "transport-icon");

    private final Slider progressSlider = new Slider(0, 1, 0);
    private final Label currentTimeLabel = new Label("0:00");
    private final Label totalTimeLabel = new Label("0:00");

    private final Slider volumeSlider = new Slider(0, 1, 0.8);
    private final Button muteButton = new Button();
    private final Region volumeIcon = Icons.of(Icons.VOLUME, 16, "transport-icon");
    private final Region volumeMuteIcon = Icons.of(Icons.VOLUME_MUTE, 16, "transport-icon");
    private final Tooltip progressTooltip = new Tooltip();

    public NowPlayingBar(PlaybackService playback) {
        this(playback, null);
    }

    public NowPlayingBar(PlaybackService playback, Runnable onOpenPlayer) {
        this.playback = playback;
        this.onOpenPlayer = onOpenPlayer;
        getStyleClass().add("now-playing-bar");
        setPadding(new Insets(10, 16, 10, 16));
        buildLeft();
        buildCenter();
        buildRight();
        wireBindings();
    }

    private void buildLeft() {
        titleLabel.getStyleClass().add("np-title");
        artistLabel.getStyleClass().add("np-artist");
        VBox info = new VBox(2, titleLabel, artistLabel);
        info.setAlignment(Pos.CENTER_LEFT);
        HBox left = new HBox(12, artwork, info);
        left.setAlignment(Pos.CENTER_LEFT);
        left.setMinWidth(220);
        left.setPrefWidth(260);
        left.setCursor(javafx.scene.Cursor.HAND);
        Tooltip.install(left, new Tooltip("Abrir o player"));
        left.setOnMouseClicked(event -> {
            if (onOpenPlayer != null) {
                onOpenPlayer.run();
            }
        });
        setLeft(left);
    }

    private void buildCenter() {
        playIcon.setVisible(true);
        pauseIcon.setVisible(false);
        repeatOneIcon.setVisible(false);
        StackPane playStack = new StackPane(playIcon, pauseIcon);
        playButton.setGraphic(playStack);
        playButton.getStyleClass().addAll("icon-button", "play-toggle");

        previousButton.setGraphic(Icons.of(Icons.PREVIOUS, 18, "transport-icon"));
        previousButton.getStyleClass().add("icon-button");
        nextButton.setGraphic(Icons.of(Icons.NEXT, 18, "transport-icon"));
        nextButton.getStyleClass().add("icon-button");
        shuffleButton.setGraphic(Icons.of(Icons.SHUFFLE, 16, "transport-icon"));
        shuffleButton.getStyleClass().add("icon-button");
        StackPane repeatStack = new StackPane(repeatIcon, repeatOneIcon);
        repeatButton.setGraphic(repeatStack);
        repeatButton.getStyleClass().add("icon-button");

        previousButton.setTooltip(new Tooltip("Faixa anterior"));
        playButton.setTooltip(new Tooltip("Reproduzir / pausar"));
        nextButton.setTooltip(new Tooltip("Proxima faixa"));
        shuffleButton.setTooltip(new Tooltip("Modo aleatorio"));
        repeatButton.setTooltip(new Tooltip("Repetir"));

        HBox transport = new HBox(10, shuffleButton, previousButton, playButton, nextButton, repeatButton);
        transport.setAlignment(Pos.CENTER);

        progressSlider.getStyleClass().addAll("progress-slider", "progress-slider-overlay");
        progressSlider.setMaxWidth(Double.MAX_VALUE);
        Tooltip.install(progressSlider, progressTooltip);

        ProgressBar played = new ProgressBar(0);
        played.getStyleClass().add("progress-fill");
        played.progressProperty().bind(progressSlider.valueProperty());
        played.setMouseTransparent(true);
        played.setMaxWidth(Double.MAX_VALUE);

        StackPane seek = new StackPane(played, progressSlider);
        seek.setAlignment(Pos.CENTER);
        HBox.setHgrow(seek, Priority.ALWAYS);

        currentTimeLabel.getStyleClass().add("time-label");
        totalTimeLabel.getStyleClass().add("time-label");

        HBox progressRow = new HBox(10, currentTimeLabel, seek, totalTimeLabel);
        progressRow.setAlignment(Pos.CENTER);

        VBox center = new VBox(6, transport, progressRow);
        center.setAlignment(Pos.CENTER);
        center.setMaxWidth(560);
        HBox.setHgrow(center, Priority.ALWAYS);
        HBox wrapper = new HBox(center);
        wrapper.setAlignment(Pos.CENTER);
        HBox.setHgrow(center, Priority.ALWAYS);
        setCenter(wrapper);
    }

    private void buildRight() {
        volumeIcon.setVisible(true);
        volumeMuteIcon.setVisible(false);
        muteButton.setGraphic(new StackPane(volumeIcon, volumeMuteIcon));
        muteButton.getStyleClass().add("volume-button");
        muteButton.setTooltip(new Tooltip("Ativar/desativar som"));

        volumeSlider.getStyleClass().addAll("volume-slider", "volume-slider-overlay");
        volumeSlider.setPrefWidth(110);

        ProgressBar volumeFill = new ProgressBar(0);
        volumeFill.getStyleClass().addAll("progress-fill", "volume-fill");
        volumeFill.progressProperty().bind(volumeSlider.valueProperty());
        volumeFill.setMouseTransparent(true);

        StackPane volumeStack = new StackPane(volumeFill, volumeSlider);
        volumeStack.setAlignment(Pos.CENTER);
        volumeStack.setMinWidth(110);
        volumeStack.setPrefWidth(110);
        volumeStack.setMaxWidth(110);

        HBox right = new HBox(8, muteButton, volumeStack);
        right.setAlignment(Pos.CENTER_RIGHT);
        right.setMinWidth(160);
        setRight(right);
    }

    private void wireBindings() {
        playButton.setOnAction(event -> playback.togglePlayPause());
        previousButton.setOnAction(event -> playback.previous());
        nextButton.setOnAction(event -> playback.next());
        shuffleButton.setOnAction(event -> playback.toggleShuffle());
        repeatButton.setOnAction(event -> playback.cycleRepeat());

        playback.currentTrackProperty().addListener((obs, old, now) -> refreshTrack(now));
        refreshTrack(playback.currentTrackProperty().get());

        playback.playingProperty().addListener((obs, old, now) -> refreshPlayIcon(now));
        refreshPlayIcon(playback.playingProperty().get());

        playback.currentTimeProperty().addListener((obs, old, now) -> updateTime(now, playback.totalTimeProperty().get()));
        playback.totalTimeProperty().addListener((obs, old, now) -> updateTime(playback.currentTimeProperty().get(), now));
        updateTime(playback.currentTimeProperty().get(), playback.totalTimeProperty().get());

        progressSlider.valueProperty().addListener((obs, old, now) -> {
            progressTooltip.setText(TimeTextProxy.formatSeconds(now.doubleValue() * totalSeconds()));
            if (progressSlider.isValueChanging() || progressSlider.isPressed()) {
                playback.seekTo(now.doubleValue());
            }
        });
        playback.progressProperty().addListener((obs, old, now) -> {
            if (!progressSlider.isValueChanging() && !progressSlider.isPressed()) {
                progressSlider.setValue(now.doubleValue());
            }
        });

        volumeSlider.setValue(playback.volumeProperty().get());
        volumeSlider.valueProperty().addListener((obs, old, now) -> playback.setVolume(now.doubleValue()));
        muteButton.setOnAction(event -> playback.toggleMute());
        playback.mutedProperty().addListener((obs, old, now) -> refreshMute(now));
        refreshMute(playback.mutedProperty().get());

        playback.shuffleProperty().addListener((obs, old, now) -> refreshShuffle(now));
        refreshShuffle(playback.shuffleProperty().get());

        playback.repeatModeProperty().addListener((obs, old, now) -> refreshRepeat(now));
        refreshRepeat(playback.repeatModeProperty().get());
    }

    private double totalSeconds() {
        Duration total = playback.totalTimeProperty().get();
        return total == null ? 0 : total.toSeconds();
    }

    private void refreshMute(boolean muted) {
        volumeIcon.setVisible(!muted);
        volumeMuteIcon.setVisible(muted);
        muteButton.getStyleClass().remove("active");
        if (muted) {
            muteButton.getStyleClass().add("active");
        }
    }

    private void refreshTrack(MediaTrack track) {
        if (track == null) {
            titleLabel.setText("Nada tocando");
            artistLabel.setText("Escolha uma faixa na biblioteca");
            artwork.setArtwork(null);
            return;
        }
        titleLabel.setText(track.title());
        artistLabel.setText(track.artist());
        artwork.setArtwork(track.artworkPath());
    }

    private void refreshPlayIcon(boolean playing) {
        playIcon.setVisible(!playing);
        pauseIcon.setVisible(playing);
    }

    private void refreshShuffle(boolean enabled) {
        shuffleButton.getStyleClass().remove("active");
        if (enabled) {
            shuffleButton.getStyleClass().add("active");
        }
    }

    private void refreshRepeat(PlaybackService.RepeatMode mode) {
        repeatButton.getStyleClass().remove("active");
        repeatIcon.setVisible(mode != PlaybackService.RepeatMode.ONE);
        repeatOneIcon.setVisible(mode == PlaybackService.RepeatMode.ONE);
        if (mode != PlaybackService.RepeatMode.OFF) {
            repeatButton.getStyleClass().add("active");
        }
    }

    private void updateTime(Duration current, Duration total) {
        double currentSeconds = current == null ? 0 : current.toSeconds();
        double totalSeconds = total == null ? 0 : total.toSeconds();
        currentTimeLabel.setText(TimeTextProxy.formatSeconds(currentSeconds));
        totalTimeLabel.setText(TimeTextProxy.formatSeconds(totalSeconds));
    }
}
