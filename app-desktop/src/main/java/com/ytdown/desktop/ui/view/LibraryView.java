package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.Navigation;
import com.ytdown.desktop.ui.component.Toaster;
import com.ytdown.desktop.ui.component.TrackCell;
import com.ytdown.desktop.util.Background;
import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.Playlist;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Aba da biblioteca local: lista as faixas baixadas/importadas, com busca,
 * importacao de pastas, remocao e envio para playlists.
 */
public final class LibraryView extends BorderPane {

    private final AppContext context;
    private final PlaybackService playback;
    private final Consumer<Navigation> navigator;
    private final FilteredList<MediaTrack> filtered;
    private final ListView<MediaTrack> listView = new ListView<>();
    private final TextField searchField = new TextField();
    private final Button clearSearchButton = new Button();
    private final Label countLabel = new Label();

    public LibraryView(AppContext context, Consumer<Navigation> navigator) {
        this.context = context;
        this.playback = context.player();
        this.navigator = navigator;
        this.filtered = new FilteredList<>(context.library().tracks(), track -> true);

        getStyleClass().add("page");
        setTop(buildHeader());
        setCenter(buildList());
        updatePlaceholder();
        context.library().tracks().addListener((javafx.collections.ListChangeListener<MediaTrack>) change -> updateCount());
        updateCount();
    }

    private Region buildHeader() {
        Label title = new Label("Biblioteca");
        title.getStyleClass().add("page-title");
        countLabel.getStyleClass().add("page-subtitle");
        VBox titles = new VBox(2, title, countLabel);

        searchField.setPromptText("Buscar por titulo ou artista");
        searchField.getStyleClass().add("search-field");
        searchField.setPrefWidth(260);

        clearSearchButton.setGraphic(Icons.of(Icons.CLOSE, 14, "button-icon"));
        clearSearchButton.getStyleClass().add("volume-button");
        clearSearchButton.setTooltip(new Tooltip("Limpar a busca"));
        clearSearchButton.setOnAction(event -> searchField.clear());
        clearSearchButton.setVisible(false);
        clearSearchButton.setManaged(false);

        searchField.textProperty().addListener((obs, old, now) -> {
            applyFilter(now);
            boolean empty = now == null || now.trim().isEmpty();
            clearSearchButton.setVisible(!empty);
            clearSearchButton.setManaged(!empty);
        });

        HBox searchBox = new HBox(2, searchField, clearSearchButton);
        searchBox.setAlignment(Pos.CENTER_LEFT);

        Button importButton = new Button("Importar pasta");
        importButton.setGraphic(Icons.of(Icons.FOLDER, 16, "button-icon"));
        importButton.getStyleClass().add("ghost-button");
        importButton.setOnAction(event -> importDirectory());

        Button playAllButton = new Button("Reproduzir tudo");
        playAllButton.setGraphic(Icons.of(Icons.PLAY, 14, "button-icon"));
        playAllButton.getStyleClass().add("primary-button");
        playAllButton.setOnAction(event -> playAll());

        Button deleteAllButton = new Button("Excluir tudo");
        deleteAllButton.setGraphic(Icons.of(Icons.TRASH, 16, "button-icon"));
        deleteAllButton.getStyleClass().add("ghost-button");
        deleteAllButton.setOnAction(event -> clearLibrary());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox tools = new HBox(10, searchBox, spacer, importButton, deleteAllButton, playAllButton);
        tools.setAlignment(Pos.CENTER_LEFT);

        VBox header = new VBox(14, titles, tools);
        header.setPadding(new Insets(24, 24, 12, 24));
        return header;
    }

    private Region buildList() {
        listView.setItems(filtered);
        listView.getStyleClass().add("track-list");
        listView.setCellFactory(view -> {
            TrackCell cell = new TrackCell(playback, true, true, this::playTrack);
            cell.setContextMenuFactory(this::buildContextMenu);
            return cell;
        });

        VBox wrapper = new VBox(listView);
        VBox.setVgrow(listView, Priority.ALWAYS);
        wrapper.setPadding(new Insets(0, 16, 16, 16));
        return wrapper;
    }

    private void applyFilter(String term) {
        String query = term == null ? "" : term.trim().toLowerCase();
        if (query.isEmpty()) {
            filtered.setPredicate(track -> true);
        } else {
            filtered.setPredicate(track -> track.title().toLowerCase().contains(query)
                    || track.artist().toLowerCase().contains(query));
        }
        updateCount();
        updatePlaceholder();
    }

    private void updatePlaceholder() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim();
        if (query.isEmpty()) {
            listView.setPlaceholder(emptyState());
        } else {
            listView.setPlaceholder(searchPlaceholder(query));
        }
    }

    private Node emptyState() {
        Region icon = Icons.of(Icons.LIBRARY, 34, "empty-icon");
        Label title = new Label("Sua biblioteca esta vazia");
        title.getStyleClass().add("empty-title");
        Label subtitle = new Label("Baixe um video do YouTube ou importe uma pasta com arquivos de midia para comecar.");
        subtitle.getStyleClass().add("empty-subtitle");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(340);
        Button action = new Button("Ir para o Download");
        action.setGraphic(Icons.of(Icons.DOWNLOAD, 16, "button-icon"));
        action.getStyleClass().add("primary-button");
        action.setOnAction(event -> {
            if (navigator != null) {
                navigator.accept(Navigation.DOWNLOAD);
            }
        });
        VBox box = new VBox(12, icon, title, subtitle, action);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("empty-state");
        return box;
    }

    private Node searchPlaceholder(String query) {
        Region icon = Icons.of(Icons.SEARCH, 30, "empty-icon");
        Label title = new Label("Nada encontrado");
        title.getStyleClass().add("empty-title");
        Label subtitle = new Label("Nenhuma faixa corresponde a \"" + query + "\".");
        subtitle.getStyleClass().add("empty-subtitle");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(340);
        VBox box = new VBox(10, icon, title, subtitle);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("empty-state");
        return box;
    }

    private void updateCount() {
        int total = context.library().tracks().size();
        int shown = filtered.size();
        String text = total == 1 ? "1 faixa" : total + " faixas";
        if (shown != total) {
            text += " (" + shown + " exibidas)";
        }
        countLabel.setText(text);
    }

    private void playAll() {
        List<MediaTrack> tracks = Collections.unmodifiableList(new ArrayList<MediaTrack>(filtered));
        if (tracks.isEmpty()) {
            return;
        }
        playback.setQueue(tracks, 0, "Biblioteca");
    }

    private void playTrack(MediaTrack track) {
        List<MediaTrack> tracks = Collections.unmodifiableList(new ArrayList<MediaTrack>(filtered));
        int index = tracks.indexOf(track);
        playback.setQueue(tracks, Math.max(index, 0), "Biblioteca");
    }

    private void clearLibrary() {
        List<MediaTrack> tracks = Collections.unmodifiableList(new ArrayList<MediaTrack>(context.library().tracks()));
        if (tracks.isEmpty()) {
            info("A biblioteca ja esta vazia.");
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(getScene() == null ? null : getScene().getWindow());
        confirm.setTitle("Excluir biblioteca");
        confirm.setHeaderText("Excluir todas as faixas da biblioteca?");
        confirm.setContentText(tracks.size() + " faixa(s) serao removidas da biblioteca. Os arquivos no disco nao serao apagados.");
        java.util.Optional<javafx.scene.control.ButtonType> answer = confirm.showAndWait();
        if (!answer.isPresent() || answer.get() != javafx.scene.control.ButtonType.OK) {
            return;
        }
        for (MediaTrack track : tracks) {
            context.library().removeTrack(track);
        }
        updateCount();
        info("Biblioteca limpa.");
    }

    private void importDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Escolha uma pasta com arquivos de midia");
        Path initial = context.outputDirectory();
        if (java.nio.file.Files.isDirectory(initial)) {
            chooser.setInitialDirectory(initial.toFile());
        }
        File selected = chooser.showDialog(getScene() == null ? null : getScene().getWindow());
        if (selected == null) {
            return;
        }
        Path directory = selected.toPath();
        Background.run(
                () -> context.library().importDirectories(Collections.singletonList(directory)),
                count -> {
                    updateCount();
                    info(count == 1 ? "1 nova faixa importada." : count + " novas faixas importadas.");
                },
                error -> error("Falha ao importar: " + error.getMessage()));
    }

    private ContextMenu buildContextMenu(MediaTrack track) {
        ContextMenu menu = new ContextMenu();

        MenuItem play = new MenuItem("Reproduzir agora");
        play.setOnAction(event -> playTrack(track));
        menu.getItems().add(play);

        MenuItem playNext = new MenuItem("Tocar em seguida");
        playNext.setOnAction(event -> {
            playback.enqueue(Collections.singletonList(track), track.title());
            info("Adicionada a fila: " + track.title());
        });
        menu.getItems().add(playNext);

        Menu addTo = new Menu("Adicionar a playlist");
        List<Playlist> playlists = context.library().playlists();
        if (playlists.isEmpty()) {
            MenuItem none = new MenuItem("Nenhuma playlist criada");
            none.setDisable(true);
            addTo.getItems().add(none);
        } else {
            for (Playlist playlist : playlists) {
                MenuItem item = new MenuItem(playlist.name());
                item.setOnAction(event -> {
                    context.library().addToPlaylist(playlist, track);
                    info("Adicionada a playlist " + playlist.name());
                });
                addTo.getItems().add(item);
            }
        }
        menu.getItems().add(addTo);

        MenuItem reveal = new MenuItem("Abrir pasta do arquivo");
        reveal.setOnAction(event -> reveal(track));
        menu.getItems().add(reveal);

        MenuItem remove = new MenuItem("Remover da biblioteca");
        remove.setOnAction(event -> {
            context.library().removeTrack(track);
            updateCount();
        });
        menu.getItems().add(remove);

        return menu;
    }

    private void reveal(MediaTrack track) {
        Path parent = track.filePath() == null ? null : track.filePath().getParent();
        if (parent == null) {
            return;
        }
        try {
            java.awt.Desktop.getDesktop().open(parent.toFile());
        } catch (Exception ex) {
            info("Nao foi possivel abrir a pasta: " + parent);
        }
    }

    private void info(String message) {
        Toaster.success(message);
    }

    private void error(String message) {
        Toaster.error(message);
    }
}
