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
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.scene.control.Alert;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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

        Button importFolderButton = new Button("Importar pasta");
        importFolderButton.setGraphic(Icons.of(Icons.FOLDER, 16, "button-icon"));
        importFolderButton.getStyleClass().add("ghost-button");
        importFolderButton.setTooltip(new javafx.scene.control.Tooltip("Importar uma pasta existente como playlist"));
        importFolderButton.setOnAction(event -> importFolderAsPlaylist());

        HBox listHeader = new HBox(10, listTitle, spacer(), importFolderButton, newButton);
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
            cell.setOnDelete(this::deleteTrackFromLibrary);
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
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(getScene() == null ? null : getScene().getWindow());
        confirm.setTitle("Excluir playlist");
        confirm.setHeaderText("Excluir a playlist do app?");
        confirm.setContentText("\"" + selected.name() + "\" sera removida do app. A pasta e os arquivos no disco nao serao apagados.");
        Optional<ButtonType> answer = confirm.showAndWait();
        if (!answer.isPresent() || answer.get() != ButtonType.OK) {
            return;
        }
        context.library().deletePlaylist(selected);
        showPlaylist(null);
        Toaster.info("Playlist \"" + selected.name() + "\" removida do app. A pasta no disco foi mantida.");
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

    private void importFolderAsPlaylist() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Escolha uma pasta para importar como playlist");
        Path initial = context.outputDirectory();
        if (java.nio.file.Files.isDirectory(initial)) {
            chooser.setInitialDirectory(initial.toFile());
        }
        File selectedDir = chooser.showDialog(getScene() == null ? null : getScene().getWindow());
        if (selectedDir == null) {
            return;
        }
        Path dir = selectedDir.toPath();
        String playlistName = dir.getFileName() == null ? "Playlist" : dir.getFileName().toString();
        Playlist playlist = context.library().ensurePlaylist(playlistName);

        // Import media files from folder into library (if not already there)
        try {
            context.library().importDirectories(Collections.singletonList(dir));
        } catch (Exception e) {
            Toaster.error("Falha ao importar pasta: " + e.getMessage());
            return;
        }

        // Link tracks from this folder to playlist
        String dirPath = dir.toAbsolutePath().normalize().toString().toLowerCase();
        int added = 0;
        Set<Long> existing = new HashSet<Long>(playlist.trackIds());
        for (MediaTrack track : context.library().tracks()) {
            if (track == null || track.filePath() == null || !track.isPersisted()) {
                continue;
            }
            String trackPath = track.filePath().toAbsolutePath().normalize().toString().toLowerCase();
            if (trackPath.startsWith(dirPath) && !existing.contains(Long.valueOf(track.id()))) {
                context.library().addToPlaylist(playlist, track);
                existing.add(Long.valueOf(track.id()));
                added++;
            }
        }

        // Refresh playlist reference after adds
        Playlist refreshed = playlist;
        for (Playlist p : context.library().playlists()) {
            if (p.id() == playlist.id()) {
                refreshed = p;
                break;
            }
        }
        playlistList.getSelectionModel().select(refreshed);
        showPlaylist(refreshed);
        Toaster.success("Playlist \"" + refreshed.name() + "\" pronta (" + added + " faixa(s) vinculada(s)).");
    }

    private List<MediaTrack> chooseTracks(Playlist target) {
        Dialog<List<MediaTrack>> dialog = new Dialog<List<MediaTrack>>();
        dialog.setTitle("Adicionar faixas");
        dialog.setHeaderText("Selecione as faixas para \"" + target.name() + "\"");
        dialog.initOwner(getScene() == null ? null : getScene().getWindow());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().getStyleClass().add("app-dialog");

        final List<SelectableTrack> items = new ArrayList<SelectableTrack>();
        Set<Long> existing = new HashSet<Long>(target.trackIds());
        for (MediaTrack track : context.library().tracks()) {
            if (track != null && track.isPersisted() && !existing.contains(Long.valueOf(track.id()))) {
                items.add(new SelectableTrack(track));
            }
        }

        final CheckBox selectAll = new CheckBox("Selecionar todas");
        selectAll.getStyleClass().add("dialog-check");
        final Label countLabel = new Label();
        countLabel.getStyleClass().add("page-subtitle");

        TextField filterField = new TextField();
        filterField.setPromptText("Buscar por titulo ou artista");
        filterField.getStyleClass().add("search-field");

        final javafx.collections.transformation.FilteredList<SelectableTrack> visible =
                new javafx.collections.transformation.FilteredList<SelectableTrack>(
                        FXCollections.observableArrayList(items), item -> true);
        filterField.textProperty().addListener((obs, oldText, newText) -> {
            String query = newText == null ? "" : newText.trim().toLowerCase();
            visible.setPredicate(item -> {
                if (query.isEmpty()) {
                    return true;
                }
                String title = item.track.title() == null ? "" : item.track.title().toLowerCase();
                String artist = item.track.artist() == null ? "" : item.track.artist().toLowerCase();
                return title.contains(query) || artist.contains(query);
            });
            updateSelectAllState(selectAll, visible);
            updateCountLabel(countLabel, visible);
        });

        final ListView<SelectableTrack> source = new ListView<SelectableTrack>(visible);
        source.setPrefSize(560, 360);
        source.getStyleClass().addAll("track-list", "dialog-list");
        source.setPlaceholder(new Label("Nenhuma faixa disponivel para adicionar."));
        source.setCellFactory(view -> new ListCell<SelectableTrack>() {
            private final CheckBox checkBox = new CheckBox();
            private final Label title = new Label();
            private final Label artist = new Label();
            private final VBox text = new VBox(2, title, artist);
            private final HBox row = new HBox(10, checkBox, text);
            {
                title.getStyleClass().add("track-title");
                artist.getStyleClass().add("track-artist");
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(4, 6, 4, 6));
                checkBox.setOnAction(e -> {
                    SelectableTrack st = getItem();
                    if (st != null) {
                        st.selected = checkBox.isSelected();
                        updateSelectAllState(selectAll, visible);
                        updateCountLabel(countLabel, visible);
                    }
                });
            }
            @Override
            protected void updateItem(SelectableTrack item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                checkBox.setSelected(item.selected);
                title.setText(item.track.title());
                artist.setText(item.track.artist() == null ? "" : item.track.artist());
                setText(null);
                setGraphic(row);
            }
        });

        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                source.refresh();
                updateSelectAllState(selectAll, visible);
                updateCountLabel(countLabel, visible);
            }
        };
        selectAll.setOnAction(e -> {
            boolean value = selectAll.isSelected();
            for (SelectableTrack st : visible) {
                st.selected = value;
            }
            refresh.run();
        });

        updateSelectAllState(selectAll, visible);
        updateCountLabel(countLabel, visible);

        VBox content = new VBox(10, filterField, selectAll, countLabel, source);
        content.setPadding(new Insets(6, 0, 0, 0));
        dialog.getDialogPane().setContent(content);
        styleDialogPane(dialog.getDialogPane());

        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return Collections.<MediaTrack>emptyList();
            }
            List<MediaTrack> selected = new ArrayList<MediaTrack>();
            for (SelectableTrack st : items) {
                if (st.selected) {
                    selected.add(st.track);
                }
            }
            return Collections.unmodifiableList(selected);
        });
        return dialog.showAndWait().orElse(Collections.<MediaTrack>emptyList());
    }

    private static void updateSelectAllState(CheckBox selectAll, List<SelectableTrack> items) {
        int selected = 0;
        for (SelectableTrack st : items) {
            if (st.selected) selected++;
        }
        if (items.isEmpty() || selected == 0) {
            selectAll.setIndeterminate(false);
            selectAll.setSelected(false);
        } else if (selected == items.size()) {
            selectAll.setIndeterminate(false);
            selectAll.setSelected(true);
        } else {
            selectAll.setIndeterminate(true);
        }
    }

    private static void updateCountLabel(Label label, List<SelectableTrack> items) {
        int selected = 0;
        for (SelectableTrack st : items) {
            if (st.selected) selected++;
        }
        label.setText(selected + " de " + items.size() + " selecionada(s)");
    }

    private void styleDialogPane(javafx.scene.control.DialogPane pane) {
        pane.getStyleClass().add("app-dialog");
        try {
            if (getScene() != null && getScene().getStylesheets() != null) {
                for (String css : getScene().getStylesheets()) {
                    if (!pane.getStylesheets().contains(css)) {
                        pane.getStylesheets().add(css);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void deleteTrackFromLibrary(MediaTrack track) {
        if (track == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(getScene() == null ? null : getScene().getWindow());
        confirm.setTitle("Excluir musica");
        confirm.setHeaderText("Excluir esta musica da biblioteca e do disco?");
        confirm.setContentText("\"" + track.title() + "\" sera removida da biblioteca e o arquivo de midia sera apagado da pasta.");
        Optional<ButtonType> answer = confirm.showAndWait();
        if (!answer.isPresent() || answer.get() != ButtonType.OK) {
            return;
        }
        MediaTrack current = playback.currentTrackProperty().get();
        if (current != null && current.id() == track.id()) {
            playback.stop();
        }
        context.library().removeTrack(track);
        showPlaylist(playlistList.getSelectionModel().getSelectedItem());
        Toaster.success("Musica excluida da biblioteca e do disco.");
    }

    private static final class SelectableTrack {
        private final MediaTrack track;
        private boolean selected;

        private SelectableTrack(MediaTrack track) {
            this.track = track;
            this.selected = false;
        }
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
        MenuItem delete = new MenuItem("Excluir da biblioteca");
        delete.setOnAction(event -> deleteTrackFromLibrary(track));
        menu.getItems().addAll(play, remove, delete);
        return menu;
    }

    private Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }
}
