package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.component.Toaster;
import com.ytdown.desktop.ui.component.TrackCell;
import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.Playlist;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Optional;

/**
 * Aba de playlists: cria, renomeia e remove playlists e gerencia as faixas
 * de cada uma (adicionar, remover, reordenar por selecao e reproduzir).
 */
public final class PlaylistsView extends BorderPane {

    private final AppContext context;
    private final PlaybackService playback;
    private final ListView<Playlist> playlistList = new ListView<>();
    private final ListView<MediaTrack> trackList = new ListView<>();
    private final ObservableList<MediaTrack> currentTracks = FXCollections.observableArrayList();
    private final Label playlistTitle = new Label("Selecione uma playlist");
    private final Label playlistSubtitle = new Label("");
    private final Button playButton = new Button("Reproduzir");
    private final Button addTracksButton = new Button("Adicionar faixas");
    private final Button deletePlaylistButton = new Button();

    public PlaylistsView(AppContext context) {
        this.context = context;
        this.playback = context.player();
        getStyleClass().add("page");
        setTop(buildHeader());
        setCenter(buildBody());
        wire();
    }

    private Region buildHeader() {
        Label title = new Label("Playlists");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Crie listas personalizadas para o seu player");
        subtitle.getStyleClass().add("page-subtitle");
        VBox header = new VBox(2, title, subtitle);
        header.setPadding(new Insets(24, 24, 8, 24));
        return header;
    }

    private Region buildBody() {
        // ---- coluna esquerda: lista de playlists ----
        Label listTitle = new Label("Suas playlists");
        listTitle.getStyleClass().add("section-title");
        Button newButton = new Button("Nova playlist");
        newButton.setGraphic(Icons.of(Icons.ADD, 16, "button-icon"));
        newButton.getStyleClass().add("primary-button");
        newButton.setOnAction(event -> createPlaylist());
        HBox listHeader = new HBox(10, listTitle, spacer(), newButton);
        listHeader.setAlignment(Pos.CENTER_LEFT);

        playlistList.setItems(context.library().playlists());
        playlistList.getStyleClass().add("playlist-list");
        playlistList.setPlaceholder(new Label("Nenhuma playlist ainda."));
        playlistList.setCellFactory(view -> new ListCell<Playlist>() {
            @Override
            protected void updateItem(Playlist item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label name = new Label(item.name());
                name.getStyleClass().add("playlist-name");
                Label size = new Label(item.sizeLabel());
                size.getStyleClass().add("playlist-size");
                VBox box = new VBox(2, name, size);
                HBox row = new HBox(10, Icons.of(Icons.PLAYLIST, 18, "playlist-icon"), box);
                row.setAlignment(Pos.CENTER_LEFT);
                setGraphic(row);
            }
        });
        playlistList.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, now) -> showPlaylist(now));

        VBox leftColumn = new VBox(12, listHeader, playlistList);
        VBox.setVgrow(playlistList, Priority.ALWAYS);
        leftColumn.getStyleClass().add("card");
        leftColumn.setPadding(new Insets(16));
        leftColumn.setMinWidth(280);
        leftColumn.setPrefWidth(320);

        // ---- coluna direita: faixas da playlist ----
        playlistTitle.getStyleClass().add("section-title");
        playlistSubtitle.getStyleClass().add("page-subtitle");
        VBox titles = new VBox(2, playlistTitle, playlistSubtitle);

        playButton.setGraphic(Icons.of(Icons.PLAY, 14, "button-icon"));
        playButton.getStyleClass().add("primary-button");
        playButton.setDisable(true);
        playButton.setOnAction(event -> playSelection());

        addTracksButton.setGraphic(Icons.of(Icons.ADD, 16, "button-icon"));
        addTracksButton.getStyleClass().add("ghost-button");
        addTracksButton.setDisable(true);
        addTracksButton.setOnAction(event -> addTracks());

        deletePlaylistButton.setGraphic(Icons.of(Icons.TRASH, 16, "button-icon"));
        deletePlaylistButton.getStyleClass().add("ghost-button");
        deletePlaylistButton.setDisable(true);
        deletePlaylistButton.setOnAction(event -> deleteSelectedPlaylist());

        HBox actions = new HBox(10, playButton, addTracksButton, deletePlaylistButton);
        actions.setAlignment(Pos.CENTER_LEFT);

        trackList.setItems(currentTracks);
        trackList.getStyleClass().add("track-list");
        trackList.setPlaceholder(new Label("Playlist vazia. Use \"Adicionar faixas\"."));
        trackList.setCellFactory(view -> {
            TrackCell cell = new TrackCell(playback, true, true, this::playTrackAt);
            cell.setContextMenuFactory(this::buildTrackMenu);
            return cell;
        });

        VBox rightColumn = new VBox(14, titles, actions, trackList);
        VBox.setVgrow(trackList, Priority.ALWAYS);
        rightColumn.getStyleClass().add("card");
        rightColumn.setPadding(new Insets(16));
        HBox.setHgrow(rightColumn, Priority.ALWAYS);

        HBox columns = new HBox(16, leftColumn, rightColumn);
        columns.setPadding(new Insets(8, 24, 24, 24));
        return columns;
    }

    private void wire() {
        playlistList.setContextMenu(buildPlaylistMenu());
    }

    private ContextMenu buildPlaylistMenu() {
        ContextMenu menu = new ContextMenu();
        MenuItem rename = new MenuItem("Renomear");
        rename.setOnAction(event -> renameSelectedPlaylist());
        MenuItem delete = new MenuItem("Excluir");
        delete.setOnAction(event -> deleteSelectedPlaylist());
        menu.getItems().addAll(rename, delete);
        return menu;
    }

    private void showPlaylist(Playlist playlist) {
        boolean present = playlist != null;
        playButton.setDisable(!present);
        addTracksButton.setDisable(!present);
        deletePlaylistButton.setDisable(!present);
        if (!present) {
            playlistTitle.setText("Selecione uma playlist");
            playlistSubtitle.setText("");
            currentTracks.clear();
            return;
        }
        playlistTitle.setText(playlist.name());
        List<MediaTrack> tracks = context.library().tracksOf(playlist);
        currentTracks.setAll(tracks);
        playlistSubtitle.setText(playlist.sizeLabel());
    }

    private void createPlaylist() {
        TextInputDialog dialog = new TextInputDialog("Nova playlist");
        dialog.setTitle("Nova playlist");
        dialog.setHeaderText(null);
        dialog.setContentText("Nome da playlist:");
        dialog.initOwner(getScene() == null ? null : getScene().getWindow());
        Optional<String> result = dialog.showAndWait();
        result.map(String::trim).filter(name -> !name.isEmpty()).ifPresent(name -> {
            Playlist created = context.library().createPlaylist(name);
            playlistList.getSelectionModel().select(created);
            Toaster.success("Playlist \"" + name + "\" criada.");
        });
    }

    private void renameSelectedPlaylist() {
        Playlist selected = playlistList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        TextInputDialog dialog = new TextInputDialog(selected.name());
        dialog.setTitle("Renomear playlist");
        dialog.setHeaderText(null);
        dialog.setContentText("Novo nome:");
        dialog.initOwner(getScene() == null ? null : getScene().getWindow());
        dialog.showAndWait().map(String::trim).filter(name -> !name.isEmpty()).ifPresent(name -> {
            context.library().renamePlaylist(new Playlist(selected.id(), name,
                    selected.createdAt(), selected.trackIds()));
            showPlaylist(playlistList.getSelectionModel().getSelectedItem());
            Toaster.success("Playlist renomeada para \"" + name + "\".");
        });
    }

    private void deleteSelectedPlaylist() {
        Playlist selected = playlistList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        context.library().deletePlaylist(selected);
        showPlaylist(null);
        Toaster.info("Playlist \"" + selected.name() + "\" excluida.");
    }

    private void addTracks() {
        Playlist selected = playlistList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        List<MediaTrack> chosen = chooseTracks(selected);
        if (chosen.isEmpty()) {
            return;
        }
        for (MediaTrack track : chosen) {
            context.library().addToPlaylist(selected, track);
        }
        showPlaylist(playlistList.getSelectionModel().getSelectedItem());
        Toaster.success(chosen.size() == 1 ? "1 faixa adicionada."
                : chosen.size() + " faixas adicionadas.");
    }

    private List<MediaTrack> chooseTracks(Playlist target) {
        Dialog<List<MediaTrack>> dialog = new Dialog<>();
        dialog.setTitle("Adicionar faixas");
        dialog.setHeaderText("Selecione as faixas para \"" + target.name() + "\"");
        dialog.initOwner(getScene() == null ? null : getScene().getWindow());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ListView<MediaTrack> source = new ListView<>();
        source.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        java.util.Set<Long> existing = new java.util.HashSet<>(target.trackIds());
        source.setItems(FXCollections.observableArrayList(context.library().tracks().stream()
                .filter(track -> !existing.contains(track.id()))
                .collect(Collectors.toList())));
        source.setPrefSize(420, 320);
        source.setCellFactory(view -> new ListCell<MediaTrack>() {
            @Override
            protected void updateItem(MediaTrack item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.title() + "  -  " + item.artist());
            }
        });
        dialog.getDialogPane().setContent(new StackPane(source));

        dialog.setResultConverter(button -> button == ButtonType.OK
                ? Collections.unmodifiableList(new ArrayList<MediaTrack>(source.getSelectionModel().getSelectedItems()))
                : Collections.<MediaTrack>emptyList());
        return dialog.showAndWait().orElse(Collections.<MediaTrack>emptyList());
    }

    private void playSelection() {
        if (currentTracks.isEmpty()) {
            return;
        }
        Playlist selected = playlistList.getSelectionModel().getSelectedItem();
        String label = selected == null ? "Playlist" : selected.name();
        playback.setQueue(Collections.unmodifiableList(new ArrayList<MediaTrack>(currentTracks)), 0, label);
    }

    private void playTrackAt(MediaTrack track) {
        int index = currentTracks.indexOf(track);
        Playlist selected = playlistList.getSelectionModel().getSelectedItem();
        String label = selected == null ? "Playlist" : selected.name();
        playback.setQueue(Collections.unmodifiableList(new ArrayList<MediaTrack>(currentTracks)), Math.max(index, 0), label);
    }

    private ContextMenu buildTrackMenu(MediaTrack track) {
        ContextMenu menu = new ContextMenu();
        MenuItem play = new MenuItem("Reproduzir agora");
        play.setOnAction(event -> playTrackAt(track));
        MenuItem remove = new MenuItem("Remover desta playlist");
        remove.setOnAction(event -> {
            Playlist selected = playlistList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                context.library().removeFromPlaylist(selected, track);
                showPlaylist(playlistList.getSelectionModel().getSelectedItem());
            }
        });
        menu.getItems().addAll(play, remove);
        return menu;
    }

    private Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }
}
