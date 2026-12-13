package com.ytdown.desktop.ui.component;

import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.ArtworkView;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.util.TimeTextProxy;
import com.ytdown.domain.model.MediaTrack;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Linha de faixa usada nas listas de biblioteca, playlists e fila.
 * Exibe o indicador de reproducao, capa, titulo, artista e duracao.
 */
public final class TrackCell extends ListCell<MediaTrack> {

    private final PlaybackService playback;
    private final boolean showArtwork;
    private final boolean showPosition;
    private final Consumer<MediaTrack> onActivate;

    private final StackPane indicator = new StackPane();
    private final Region indicatorPlay = Icons.of(Icons.PLAY, 12, "track-play-icon");
    private final Label indexLabel = new Label();
    private final ArtworkView artwork;
    private final Label titleLabel = new Label();
    private final Label artistLabel = new Label();
    private final Label metaLabel = new Label();
    private final Button deleteButton = new Button();
    private final HBox row = new HBox(12);

    private Function<MediaTrack, ContextMenu> contextMenuFactory;
    private Consumer<MediaTrack> onDelete;
    private boolean hovered;

    public TrackCell(PlaybackService playback,
                     boolean showArtwork,
                     boolean showPosition,
                     Consumer<MediaTrack> onActivate) {
        this.playback = playback;
        this.showArtwork = showArtwork;
        this.showPosition = showPosition;
        this.onActivate = onActivate;

        getStyleClass().add("track-cell");
        artwork = showArtwork ? new ArtworkView(44, 8) : null;

        indicator.getStyleClass().add("track-indicator");
        indicator.setMinSize(20, 20);
        indicator.setPrefSize(20, 20);
        indicator.setMaxSize(20, 20);
        indexLabel.getStyleClass().add("track-index");
        indexLabel.setAlignment(Pos.CENTER);
        indicator.getChildren().addAll(indexLabel);
        indicatorPlay.setVisible(false);
        indicator.setOnMouseClicked(event -> {
            if (getItem() != null && onActivate != null) {
                onActivate.accept(getItem());
            }
        });

        titleLabel.getStyleClass().add("track-title");
        artistLabel.getStyleClass().add("track-artist");
        metaLabel.getStyleClass().add("track-meta");

        deleteButton.setGraphic(Icons.of(Icons.TRASH, 14, "button-icon"));
        deleteButton.getStyleClass().addAll("icon-button", "track-delete-button");
        deleteButton.setTooltip(new Tooltip("Excluir"));
        deleteButton.setVisible(false);
        deleteButton.setManaged(false);
        deleteButton.setOnAction(event -> {
            MediaTrack track = getItem();
            if (track != null && onDelete != null) {
                onDelete.accept(track);
            }
            event.consume();
        });

        VBox info = new VBox(2, titleLabel, artistLabel);
        info.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(info, Priority.ALWAYS);

        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(4, 8, 4, 8));
        if (showPosition) {
            row.getChildren().add(indicator);
        }
        if (showArtwork) {
            row.getChildren().add(artwork);
        }
        row.getChildren().addAll(info, metaLabel, deleteButton);

        setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && getItem() != null && onActivate != null) {
                onActivate.accept(getItem());
            }
        });
        setOnMouseEntered(event -> {
            hovered = true;
            refreshIndicator();
        });
        setOnMouseExited(event -> {
            hovered = false;
            refreshIndicator();
        });

        if (playback != null) {
            playback.currentTrackProperty().addListener((obs, old, now) -> refreshIndicator());
        }
    }

    public void setContextMenuFactory(Function<MediaTrack, ContextMenu> factory) {
        this.contextMenuFactory = factory;
    }

    public void setOnDelete(Consumer<MediaTrack> onDelete) {
        this.onDelete = onDelete;
        updateDeleteVisibility();
    }

    @Override
    protected void updateItem(MediaTrack track, boolean empty) {
        super.updateItem(track, empty);
        if (empty || track == null) {
            setText(null);
            setGraphic(null);
            setContextMenu(null);
            return;
        }
        titleLabel.setText(track.title());
        artistLabel.setText(track.artist());
        metaLabel.setText(metaText(track));
        if (showArtwork && artwork != null) {
            artwork.setArtwork(track.artworkPath());
        }
        if (showPosition) {
            indexLabel.setText(String.valueOf(getIndex() + 1));
        }
        setGraphic(row);
        setContextMenu(contextMenuFactory == null ? null : contextMenuFactory.apply(track));
        updateDeleteVisibility();
        refreshIndicator();
    }

    private static String metaText(MediaTrack track) {
        if (track.duration() != null && !track.duration().isZero()) {
            return TimeTextProxy.format(track.duration());
        }
        return track.mediaType() == null ? "" : track.mediaType().label();
    }

    private void updateDeleteVisibility() {
        boolean showDelete = onDelete != null && !isEmpty() && getItem() != null && hovered;
        deleteButton.setVisible(showDelete);
        deleteButton.setManaged(showDelete);
    }

    private void refreshIndicator() {
        if (onDelete != null) {
            updateDeleteVisibility();
        }
        if (!showPosition) {
            return;
        }
        if (getItem() == null) {
            indicator.getChildren().clear();
            indicator.setCursor(Cursor.DEFAULT);
            return;
        }
        MediaTrack current = playback == null ? null : playback.currentTrackProperty().get();
        boolean isCurrent = current != null && current.filePath().equals(getItem().filePath());
        boolean showPlay = hovered || isCurrent;

        indicator.getChildren().clear();
        if (showPlay) {
            indicatorPlay.setVisible(true);
            indicator.getChildren().add(indicatorPlay);
            indicator.setCursor(Cursor.HAND);
        } else {
            indicator.getChildren().add(indexLabel);
            indicator.setCursor(Cursor.DEFAULT);
        }
        getStyleClass().remove("track-cell-active");
        if (isCurrent) {
            getStyleClass().add("track-cell-active");
        }
    }
}
