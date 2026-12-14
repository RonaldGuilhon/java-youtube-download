package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.Navigation;
import com.ytdown.desktop.ui.component.Toaster;
import com.ytdown.desktop.ui.component.TrackCell;
import com.ytdown.desktop.util.Background;
import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.MediaType;
import com.ytdown.domain.model.Playlist;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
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
import javafx.scene.control.ComboBox;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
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
    private enum MediaFilter { ALL, AUDIO, VIDEO }

    private final FilteredList<MediaTrack> filtered;
    private final SortedList<MediaTrack> sorted;
    private final ComboBox<String> sortBox = new ComboBox<>();
    private final ListView<MediaTrack> listView = new ListView<>();
    private final TextField searchField = new TextField();
    private final Button clearSearchButton = new Button();
    private final Label countLabel = new Label();
    private MediaFilter mediaFilter = MediaFilter.ALL;
    private final StackPane contentPane = new StackPane();
    private final FlowPane videoGrid = new FlowPane();
    private final ScrollPane videoScroll = new ScrollPane(videoGrid);
    private final Label videoEmpty = new Label("Nenhum video na biblioteca.");

    public LibraryView(AppContext context, Consumer<Navigation> navigator) {
        this.context = context;
        this.playback = context.player();
        this.navigator = navigator;
        this.filtered = new FilteredList<>(context.library().tracks(), track -> true);
        this.sorted = new SortedList<>(filtered);

        getStyleClass().add("page");
        setTop(buildHeader());
        setCenter(buildList());
        updatePlaceholder();
        context.library().tracks().addListener((javafx.collections.ListChangeListener<MediaTrack>) change -> updateCount());
        sorted.addListener((javafx.collections.ListChangeListener<MediaTrack>) change -> refreshVideoGrid());
        updateCount();
        refreshVideoGrid();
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

        ToggleGroup filterGroup = new ToggleGroup();
        ToggleButton allFilter = filterChip("Todas", filterGroup, MediaFilter.ALL);
        ToggleButton audioFilter = filterChip("Musicas", filterGroup, MediaFilter.AUDIO);
        ToggleButton videoFilter = filterChip("Videos", filterGroup, MediaFilter.VIDEO);
        allFilter.setSelected(true);
        filterGroup.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) {
                return;
            }
            mediaFilter = (MediaFilter) now.getUserData();
            applyFilter(searchField.getText());
            updateContentMode();
        });
        HBox filters = new HBox(6, allFilter, audioFilter, videoFilter);
        filters.setAlignment(Pos.CENTER_LEFT);

        sortBox.getItems().addAll("Mais recentes", "Titulo (A-Z)", "Artista (A-Z)", "Duracao");
        sortBox.setValue("Mais recentes");
        sortBox.getStyleClass().add("combo");
        sortBox.setTooltip(new Tooltip("Ordenar a biblioteca"));
        sortBox.valueProperty().addListener((obs, old, now) -> applySort(now));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox tools = new HBox(10, searchBox, filters, sortBox, spacer, importButton, deleteAllButton, playAllButton);
        tools.setAlignment(Pos.CENTER_LEFT);

        VBox header = new VBox(14, titles, tools);
        header.setPadding(new Insets(24, 24, 12, 24));
        return header;
    }

    private ToggleButton filterChip(String text, ToggleGroup group, MediaFilter filter) {
        ToggleButton button = new ToggleButton(text);
        button.setToggleGroup(group);
        button.setUserData(filter);
        button.getStyleClass().add("filter-chip");
        return button;
    }

    private void applySort(String option) {
        if (option == null || option.equals("Mais recentes")) {
            sorted.setComparator(null);
            return;
        }
        if (option.equals("Titulo (A-Z)")) {
            sorted.setComparator(java.util.Comparator.comparing(
                    (MediaTrack track) -> track.title() == null ? "" : track.title().toLowerCase()));
            return;
        }
        if (option.equals("Artista (A-Z)")) {
            sorted.setComparator(java.util.Comparator
                    .comparing((MediaTrack track) -> track.artist() == null ? "" : track.artist().toLowerCase())
                    .thenComparing(track -> track.title() == null ? "" : track.title().toLowerCase()));
            return;
        }
        sorted.setComparator(java.util.Comparator.comparing(
                (MediaTrack track) -> track.duration() == null ? java.time.Duration.ZERO : track.duration())
                .reversed());
    }

    /** Foca o campo de busca (atalho Ctrl+F). */
    public void focusSearch() {
        searchField.requestFocus();
        searchField.selectAll();
    }

    private Region buildList() {
        listView.setItems(sorted);
        listView.getStyleClass().add("track-list");
        listView.setCellFactory(view -> {
            TrackCell cell = new TrackCell(playback, true, true, this::playTrack);
            cell.setContextMenuFactory(this::buildContextMenu);
            cell.setOnDelete(this::deleteTrack);
            return cell;
        });

        videoGrid.setHgap(16);
        videoGrid.setVgap(16);
        videoGrid.setPadding(new Insets(4, 4, 16, 4));
        videoGrid.setPrefWrapLength(900);
        videoScroll.setFitToWidth(true);
        videoScroll.getStyleClass().add("video-scroll");
        videoScroll.setVisible(false);
        videoScroll.setManaged(false);

        contentPane.getChildren().addAll(listView, videoScroll);
        VBox wrapper = new VBox(contentPane);
        VBox.setVgrow(contentPane, Priority.ALWAYS);
        wrapper.setPadding(new Insets(0, 16, 16, 16));
        return wrapper;
    }

    private void updateContentMode() {
        boolean videos = mediaFilter == MediaFilter.VIDEO;
        listView.setVisible(!videos);
        listView.setManaged(!videos);
        videoScroll.setVisible(videos);
        videoScroll.setManaged(videos);
    }

    private void refreshVideoGrid() {
        videoGrid.getChildren().clear();
        int shown = 0;
        for (MediaTrack track : sorted) {
            if (track.mediaType() == MediaType.VIDEO) {
                videoGrid.getChildren().add(videoCard(track));
                shown++;
            }
        }
        if (shown == 0) {
            videoEmpty.getStyleClass().add("empty-subtitle");
            VBox box = new VBox(8, Icons.of(Icons.VIDEO, 34, "empty-icon"), videoEmpty);
            box.setAlignment(Pos.CENTER);
            box.getStyleClass().add("empty-state");
            videoGrid.getChildren().add(box);
        }
    }

    private Node videoCard(MediaTrack track) {
        StackPane thumb = new StackPane();
        thumb.getStyleClass().add("video-thumb");
        thumb.setMinSize(240, 135);
        thumb.setPrefSize(240, 135);
        thumb.setMaxSize(240, 135);

        ImageView image = new ImageView();
        image.setFitWidth(240);
        image.setFitHeight(135);
        image.setPreserveRatio(true);
        image.setSmooth(true);
        if (track.artworkPath() != null && java.nio.file.Files.isRegularFile(track.artworkPath())) {
            try {
                Image loaded = new Image(track.artworkPath().toUri().toString(), 240, 135, true, true, true);
                if (!loaded.isError()) {
                    image.setImage(loaded);
                }
            } catch (RuntimeException ignored) {
                // mantem placeholder
            }
        }
        if (image.getImage() == null) {
            thumb.getChildren().add(Icons.of(Icons.VIDEO, 34, "video-thumb-icon"));
        }
        Rectangle clip = new Rectangle(240, 135);
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        thumb.setClip(clip);

        Region play = Icons.of(Icons.PLAY, 36, "video-card-play");
        StackPane.setAlignment(play, Pos.CENTER);
        Label duration = new Label(track.duration() == null || track.duration().isZero()
                ? "" : com.ytdown.desktop.util.TimeTextProxy.format(track.duration()));
        duration.getStyleClass().add("video-duration");
        StackPane.setAlignment(duration, Pos.BOTTOM_RIGHT);
        thumb.getChildren().addAll(image, play, duration);

        Label title = new Label(track.title());
        title.getStyleClass().add("video-card-title");
        title.setWrapText(true);
        title.setMaxWidth(240);
        Label artist = new Label(track.artist());
        artist.getStyleClass().add("video-card-artist");

        VBox card = new VBox(8, thumb, title, artist);
        card.getStyleClass().add("video-card");
        card.setPrefWidth(240);
        card.setOnMouseClicked(event -> playTrack(track));
        card.setOnContextMenuRequested(event -> {
            ContextMenu menu = buildContextMenu(track);
            menu.show(card, event.getScreenX(), event.getScreenY());
            event.consume();
        });
        return card;
    }

    private void applyFilter(String term) {
        String query = term == null ? "" : term.trim().toLowerCase();
        filtered.setPredicate(track -> matchesQuery(track, query) && matchesType(track));
        updateCount();
        updatePlaceholder();
    }

    private static boolean matchesQuery(MediaTrack track, String query) {
        if (query.isEmpty()) {
            return true;
        }
        String title = track.title() == null ? "" : track.title().toLowerCase();
        String artist = track.artist() == null ? "" : track.artist().toLowerCase();
        return title.contains(query) || artist.contains(query);
    }

    private boolean matchesType(MediaTrack track) {
        if (mediaFilter == MediaFilter.ALL) {
            return true;
        }
        if (mediaFilter == MediaFilter.VIDEO) {
            return track.mediaType() == MediaType.VIDEO;
        }
        return track.mediaType() == MediaType.AUDIO;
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
        int videos = 0;
        for (MediaTrack track : context.library().tracks()) {
            if (track.mediaType() == MediaType.VIDEO) {
                videos++;
            }
        }
        int audios = total - videos;
        int shown = filtered.size();
        String text = total + (total == 1 ? " item" : " itens")
                + "  -  " + audios + " musica(s)  -  " + videos + " video(s)";
        if (shown != total) {
            text += " (" + shown + " exibidos)";
        }
        countLabel.setText(text);
    }

    private void playAll() {
        List<MediaTrack> tracks = Collections.unmodifiableList(new ArrayList<MediaTrack>(sorted));
        if (tracks.isEmpty()) {
            return;
        }
        playback.setQueue(tracks, 0, "Biblioteca");
    }

    private void playTrack(MediaTrack track) {
        List<MediaTrack> tracks = Collections.unmodifiableList(new ArrayList<MediaTrack>(sorted));
        int index = tracks.indexOf(track);
        playback.setQueue(tracks, Math.max(index, 0), "Biblioteca");
    }

    private void deleteTrack(MediaTrack track) {
        if (track == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(getScene() == null ? null : getScene().getWindow());
        confirm.setTitle("Excluir musica");
        confirm.setHeaderText("Excluir esta musica da biblioteca e do disco?");
        confirm.setContentText("\"" + track.title() + "\" sera removida da biblioteca e o arquivo de midia sera apagado da pasta.");
        java.util.Optional<javafx.scene.control.ButtonType> answer = confirm.showAndWait();
        if (!answer.isPresent() || answer.get() != javafx.scene.control.ButtonType.OK) {
            return;
        }
        stopIfPlaying(track);
        context.library().removeTrack(track);
        updateCount();
        info("Musica excluida da biblioteca e do disco.");
    }

    private void stopIfPlaying(MediaTrack track) {
        MediaTrack current = playback.currentTrackProperty().get();
        if (current != null && current.id() == track.id()) {
            playback.stop();
        }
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
        confirm.setHeaderText("Excluir todas as faixas da biblioteca e do disco?");
        confirm.setContentText(tracks.size() + " faixa(s) serao removidas da biblioteca e os arquivos de midia serao apagados da pasta.");
        java.util.Optional<javafx.scene.control.ButtonType> answer = confirm.showAndWait();
        if (!answer.isPresent() || answer.get() != javafx.scene.control.ButtonType.OK) {
            return;
        }
        MediaTrack current = playback.currentTrackProperty().get();
        if (current != null) {
            for (MediaTrack track : tracks) {
                if (track.id() == current.id()) {
                    playback.stop();
                    break;
                }
            }
        }
        for (MediaTrack track : tracks) {
            context.library().removeTrack(track);
        }
        updateCount();
        info("Biblioteca limpa e arquivos excluidos do disco.");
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

        MenuItem remove = new MenuItem("Excluir da biblioteca");
        remove.setOnAction(event -> deleteTrack(track));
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
