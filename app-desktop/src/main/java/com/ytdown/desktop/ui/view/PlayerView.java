package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.ArtworkView;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.Navigation;
import com.ytdown.desktop.ui.component.TrackCell;
import com.ytdown.desktop.util.TimeTextProxy;
import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.MediaType;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.MediaView;
import javafx.util.Duration;

import java.util.function.Consumer;

/**
 * Aba do player, inspirada no Spotify: capa grande, controles centrais,
 * modo aleatorio, repeticao e a fila de reproducao ao lado.
 */
public final class PlayerView extends BorderPane {

    private final PlaybackService playback;
    private final Consumer<Navigation> navigator;

    private final ArtworkView artwork = new ArtworkView(260, 16);
    private final MediaView mediaView = new MediaView();
    private final Label titleLabel = new Label("Nada tocando");
    private final Label artistLabel = new Label("");
    private final Label queueLabel = new Label("Fila vazia");

    private final Button shuffleButton = new Button();
    private final Button previousButton = new Button();
    private final Button playButton = new Button();
    private final Button nextButton = new Button();
    private final Button repeatButton = new Button();
    private final Region playIcon = Icons.of(Icons.PLAY, 26, "transport-icon");
    private final Region pauseIcon = Icons.of(Icons.PAUSE, 26, "transport-icon");
    private final Region repeatIcon = Icons.of(Icons.REPEAT, 18, "transport-icon");
    private final Region repeatOneIcon = Icons.of(Icons.REPEAT_ONE, 18, "transport-icon");

    private final Slider progressSlider = new Slider(0, 1, 0);
    private final Label currentTimeLabel = new Label("0:00");
    private final Label totalTimeLabel = new Label("0:00");
    private final Slider volumeSlider = new Slider(0, 1, 0.8);
    private final Button muteButton = new Button();
    private final Region volumeIcon = Icons.of(Icons.VOLUME, 16, "transport-icon");
    private final Region volumeMuteIcon = Icons.of(Icons.VOLUME_MUTE, 16, "transport-icon");
    private final Tooltip progressTooltip = new Tooltip();

    private final ObservableList<MediaTrack> queueItems = FXCollections.observableArrayList();
    private final ListView<MediaTrack> queueView = new ListView<>(queueItems);

    public PlayerView(AppContext context, Consumer<Navigation> navigator) {
        this.playback = context.player();
        this.navigator = navigator;
        getStyleClass().add("page");
        setCenter(buildHero());
        setRight(buildQueue());
        wire();
    }

    // ---------------------------------------------------------------- layout ----

    private Region buildHero() {
        mediaView.setPreserveRatio(true);
        mediaView.setFitWidth(440);
        mediaView.setFitHeight(248);
        mediaView.setVisible(false);
        mediaView.setManaged(false);
        mediaView.mediaPlayerProperty().bind(playback.mediaPlayerProperty());
        StackPane artworkHolder = new StackPane(artwork, mediaView);
        artworkHolder.getStyleClass().add("hero-artwork");

        titleLabel.getStyleClass().add("hero-title");
        artistLabel.getStyleClass().add("hero-artist");
        queueLabel.getStyleClass().add("hero-queue");
        titleLabel.setWrapText(true);

        buildTransportButtons();

        HBox transport = new HBox(18, shuffleButton, previousButton, playButton, nextButton, repeatButton);
        transport.setAlignment(Pos.CENTER_LEFT);

        progressSlider.getStyleClass().add("progress-slider");
        progressSlider.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(progressSlider, Priority.ALWAYS);
        Tooltip.install(progressSlider, progressTooltip);
        currentTimeLabel.getStyleClass().add("time-label");
        totalTimeLabel.getStyleClass().add("time-label");
        HBox progressRow = new HBox(10, currentTimeLabel, progressSlider, totalTimeLabel);
        progressRow.setAlignment(Pos.CENTER);

        volumeIcon.setVisible(true);
        volumeMuteIcon.setVisible(false);
        muteButton.setGraphic(new StackPane(volumeIcon, volumeMuteIcon));
        muteButton.getStyleClass().add("volume-button");
        muteButton.setTooltip(new Tooltip("Ativar/desativar som"));

        volumeSlider.getStyleClass().add("volume-slider");
        volumeSlider.setPrefWidth(160);
        HBox volumeRow = new HBox(8, muteButton, volumeSlider);
        volumeRow.setAlignment(Pos.CENTER_LEFT);

        VBox info = new VBox(10, titleLabel, artistLabel, queueLabel, transport, progressRow, volumeRow);
        info.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(info, Priority.ALWAYS);
        info.setMaxWidth(560);

        HBox hero = new HBox(36, artworkHolder, info);
        hero.setAlignment(Pos.CENTER_LEFT);
        hero.setPadding(new Insets(32, 24, 24, 24));
        return hero;
    }

    private void buildTransportButtons() {
        shuffleButton.setGraphic(Icons.of(Icons.SHUFFLE, 18, "transport-icon"));
        shuffleButton.getStyleClass().addAll("icon-button", "big");
        previousButton.setGraphic(Icons.of(Icons.PREVIOUS, 22, "transport-icon"));
        previousButton.getStyleClass().addAll("icon-button", "big");
        nextButton.setGraphic(Icons.of(Icons.NEXT, 22, "transport-icon"));
        nextButton.getStyleClass().addAll("icon-button", "big");
        StackPane repeatStack = new StackPane(repeatIcon, repeatOneIcon);
        repeatButton.setGraphic(repeatStack);
        repeatButton.getStyleClass().addAll("icon-button", "big");

        playIcon.setVisible(true);
        pauseIcon.setVisible(false);
        playButton.setGraphic(new StackPane(playIcon, pauseIcon));
        playButton.getStyleClass().addAll("icon-button", "play-toggle", "big");

        shuffleButton.setTooltip(new Tooltip("Modo aleatorio"));
        previousButton.setTooltip(new Tooltip("Faixa anterior"));
        playButton.setTooltip(new Tooltip("Reproduzir / pausar"));
        nextButton.setTooltip(new Tooltip("Proxima faixa"));
        repeatButton.setTooltip(new Tooltip("Repetir"));
    }

    private Region buildQueue() {
        Label header = new Label("Fila de reproducao");
        header.getStyleClass().add("section-title");

        queueView.getStyleClass().add("track-list");
        queueView.setPlaceholder(queueEmptyState());
        queueView.setPrefWidth(360);
        queueView.setMinWidth(300);
        queueView.setCellFactory(view -> {
            TrackCell cell = new TrackCell(playback, false, true, this::playQueueItem);
            return cell;
        });

        VBox box = new VBox(12, header, queueView);
        VBox.setVgrow(queueView, Priority.ALWAYS);
        box.setPadding(new Insets(32, 24, 24, 8));
        box.setMinWidth(300);
        return box;
    }

    // ------------------------------------------------------------- comportamento ----

    private void wire() {
        playButton.setOnAction(event -> playback.togglePlayPause());
        previousButton.setOnAction(event -> playback.previous());
        nextButton.setOnAction(event -> playback.next());
        shuffleButton.setOnAction(event -> playback.toggleShuffle());
        repeatButton.setOnAction(event -> playback.cycleRepeat());

        playback.currentTrackProperty().addListener((obs, old, now) -> refreshTrack(now));
        playback.playingProperty().addListener((obs, old, now) -> refreshPlayIcon(now));
        playback.shuffleProperty().addListener((obs, old, now) -> refreshShuffle(now));
        playback.repeatModeProperty().addListener((obs, old, now) -> refreshRepeat(now));

        playback.currentTimeProperty().addListener((obs, old, now) ->
                updateTimes(now, playback.totalTimeProperty().get()));
        playback.totalTimeProperty().addListener((obs, old, now) ->
                updateTimes(playback.currentTimeProperty().get(), now));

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

        refreshTrack(playback.currentTrackProperty().get());
        refreshPlayIcon(playback.playingProperty().get());
        refreshShuffle(playback.shuffleProperty().get());
        refreshRepeat(playback.repeatModeProperty().get());
        updateTimes(playback.currentTimeProperty().get(), playback.totalTimeProperty().get());
        refreshQueue();
    }

    private double totalSeconds() {
        Duration total = playback.totalTimeProperty().get();
        return total == null ? 0 : total.toSeconds();
    }

    private void refreshMute(boolean muted) {
        volumeIcon.setVisible(!muted);
        volumeMuteIcon.setVisible(muted);
    }

    private Region queueEmptyState() {
        Region icon = Icons.of(Icons.QUEUE, 32, "empty-icon");
        Label title = new Label("A fila esta vazia");
        title.getStyleClass().add("empty-title");
        Label subtitle = new Label("Escolha uma faixa na biblioteca para comecar a ouvir.");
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
        queueLabel.setText(playback.queueLabel() + "  -  " + queueItems.size() + " faixa(s)");
    }

    private void refreshTrack(MediaTrack track) {
        refreshQueue();
        if (track == null) {
            titleLabel.setText("Nada tocando");
            artistLabel.setText("Escolha uma faixa na biblioteca");
            artwork.setArtwork(null);
            setVideoMode(false);
            return;
        }
        titleLabel.setText(track.title());
        artistLabel.setText(track.artist());
        artwork.setArtwork(track.artworkPath());
        setVideoMode(track.mediaType() == MediaType.VIDEO);
    }

    private void setVideoMode(boolean video) {
        mediaView.setVisible(video);
        mediaView.setManaged(video);
        artwork.setVisible(!video);
        artwork.setManaged(!video);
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

    private void updateTimes(Duration current, Duration total) {
        double currentSeconds = current == null ? 0 : current.toSeconds();
        double totalSeconds = total == null ? 0 : total.toSeconds();
        currentTimeLabel.setText(TimeTextProxy.formatSeconds(currentSeconds));
        totalTimeLabel.setText(TimeTextProxy.formatSeconds(totalSeconds));
    }

    private void playQueueItem(MediaTrack track) {
        int index = queueItems.indexOf(track);
        if (index >= 0) {
            playback.playIndex(index);
        }
    }
}
