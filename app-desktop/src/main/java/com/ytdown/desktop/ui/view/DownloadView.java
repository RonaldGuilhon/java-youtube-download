package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.component.Toaster;
import com.ytdown.desktop.util.Background;
import com.ytdown.desktop.util.TimeTextProxy;
import com.ytdown.domain.model.AudioFormat;
import com.ytdown.domain.model.DownloadProgress;
import com.ytdown.domain.model.DownloadRequest;
import com.ytdown.domain.model.DownloadResult;
import com.ytdown.domain.model.MediaInspection;
import com.ytdown.domain.model.MediaType;
import com.ytdown.domain.model.VideoMetadata;
import com.ytdown.domain.model.Playlist;
import com.ytdown.domain.model.VideoQuality;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;

/**
 * Aba de download: analisa uma URL (video ou playlist), apresenta os metadados
 * e permite escolher entre baixar o video ou apenas o audio.
 */
public final class DownloadView extends BorderPane {

    private final AppContext context;

    private final TextField urlField = new TextField();
    private final Button analyzeButton = new Button("Analisar");
    private final Button clearButton = new Button();
    private final Button pasteButton = new Button("Colar");
    private final Region analyzeIcon = Icons.of(Icons.SEARCH, 16, "button-icon");
    private final ProgressIndicator analyzeSpinner = new ProgressIndicator();

    private final ToggleGroup mediaGroup = new ToggleGroup();
    private final ToggleButton videoToggle = new ToggleButton("Video");
    private final ToggleButton audioToggle = new ToggleButton("Somente audio");
    private final ComboBox<VideoQuality> qualityBox = new ComboBox<>();
    private final ComboBox<AudioFormat> formatBox = new ComboBox<>();
    private final ComboBox<Integer> bitrateBox = new ComboBox<>();
    private final Label qualityLabel = new Label("Qualidade");
    private final Label formatLabel = new Label("Formato do audio");
    private final Label bitrateLabel = new Label("Bitrate (kbps)");

    private final CheckBox playlistCheck = new CheckBox("Selecionar todos os itens");
    private final Spinner<Integer> playlistLimit = new Spinner<>(0, 5000, 0, 1);
    private final CheckBox thumbnailCheck = new CheckBox("Baixar a capa (miniatura)");
    private final CheckBox metadataCheck = new CheckBox("Gravar titulo e autor no arquivo");
    private final HBox playlistOptionsRow = new HBox(14);
    private final Label playlistSelectionLabel = new Label("");

    private final TextField outputField = new TextField();
    private final Button chooseFolderButton = new Button("Escolher");

    private final Button downloadButton = new Button("Baixar");
    private final Button cancelButton = new Button("Cancelar");

    private final ProgressBar progressBar = new ProgressBar(0);
    private final Label statusLabel = new Label("Informe uma URL para comecar.");
    private final Label detailLabel = new Label("");
    private final TextArea logArea = new TextArea();

    private final ImageView previewImage = new ImageView();
    private final Label previewTitle = new Label("Nenhuma midia analisada");
    private final Label previewSubtitle = new Label("");
    private final ListView<PlaylistEntry> playlistItems = new ListView<>();
    private final VBox previewBox = new VBox(12);

    private final ObjectProperty<MediaInspection> inspection = new SimpleObjectProperty<>();
    private boolean busy;
    private int plannedTotal;
    private int completedItems;
    private int currentItemIndex;
    private int failedItems;
    private java.util.Set<Integer> completedItemIndexes = new java.util.HashSet<Integer>();
    private java.util.Set<Integer> failedItemIndexes = new java.util.HashSet<Integer>();
    private Playlist targetPlaylist;

    public DownloadView(AppContext context) {
        this.context = context;
        getStyleClass().add("page");
        analyzeSpinner.setPrefSize(16, 16);
        analyzeSpinner.setMinSize(16, 16);
        analyzeSpinner.setMaxSize(16, 16);
        analyzeSpinner.getStyleClass().add("button-spinner");
        setTop(buildHeader());
        setCenter(buildBody());
        wire();
        loadPreferences();
    }

    // --------------------------------------------------------------- layout ----

    private Region buildHeader() {
        Label title = new Label("Baixar do YouTube");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Cole o link de um video ou de uma playlist. O app detecta automaticamente.");
        subtitle.getStyleClass().add("page-subtitle");
        VBox header = new VBox(2, title, subtitle);
        header.setPadding(new Insets(24, 24, 8, 24));
        return header;
    }

    private Region buildBody() {
        urlField.setPromptText("https://www.youtube.com/watch?v=...  ou  .../playlist?list=...");
        urlField.getStyleClass().add("url-field");
        HBox.setHgrow(urlField, Priority.ALWAYS);

        pasteButton.setGraphic(Icons.of(Icons.PASTE, 16, "button-icon"));
        pasteButton.getStyleClass().add("ghost-button");
        pasteButton.setTooltip(new Tooltip("Colar um link copiado"));
        pasteButton.setOnAction(event -> pasteFromClipboard());

        analyzeButton.setGraphic(analyzeIcon);
        analyzeButton.getStyleClass().add("primary-button");

        clearButton.setGraphic(Icons.of(Icons.TRASH, 16, "button-icon"));
        clearButton.getStyleClass().add("ghost-button");
        clearButton.setTooltip(new Tooltip("Limpar a analise atual"));
        clearButton.setOnAction(event -> reset());

        HBox urlRow = new HBox(10, urlField, pasteButton, analyzeButton, clearButton);
        urlRow.setAlignment(Pos.CENTER);

        Label hint = new Label("Cole o link com o botao Colar, arraste-o para a janela ou pressione Enter para analisar.");
        hint.getStyleClass().add("detail-line");

        VBox urlBox = new VBox(8, urlRow, hint);
        VBox content = new VBox(18,
                card("Link do YouTube", urlBox),
                buildOptionsCard(),
                buildOutputCard(),
                buildActionCard(),
                buildPreviewCard());
        content.setPadding(new Insets(8, 24, 24, 24));

        ScrollPane scroll = new ScrollPane(content);
        scroll.getStyleClass().add("page-scroll");
        scroll.setFitToWidth(true);
        return scroll;
    }

    private Region buildOptionsCard() {
        videoToggle.setToggleGroup(mediaGroup);
        audioToggle.setToggleGroup(mediaGroup);
        videoToggle.getStyleClass().add("segment");
        audioToggle.getStyleClass().add("segment");
        videoToggle.setSelected(true);
        HBox segments = new HBox(videoToggle, audioToggle);
        segments.getStyleClass().add("segmented");

        qualityBox.setItems(FXCollections.observableArrayList(VideoQuality.values()));
        qualityBox.getStyleClass().add("combo");
        formatBox.setItems(FXCollections.observableArrayList(AudioFormat.values()));
        formatBox.getStyleClass().add("combo");
        bitrateBox.setItems(FXCollections.observableArrayList(128, 192, 256, 320));
        bitrateBox.getStyleClass().add("combo");

        HBox qualityRow = new HBox(10, labeled(qualityLabel, qualityBox));
        HBox audioRow = new HBox(10, labeled(formatLabel, formatBox), labeled(bitrateLabel, bitrateBox));

        playlistSelectionLabel.getStyleClass().add("detail-line");

        Button selectAll = new Button("Selecionar todos");
        selectAll.getStyleClass().add("mini-button");
        selectAll.setOnAction(event -> setAllPlaylistSelected(true));
        Button clearSelection = new Button("Desmarcar todos");
        clearSelection.getStyleClass().add("mini-button");
        clearSelection.setOnAction(event -> setAllPlaylistSelected(false));

        playlistOptionsRow.getChildren().setAll(playlistCheck, selectAll, clearSelection, playlistSelectionLabel);
        playlistOptionsRow.setAlignment(Pos.CENTER_LEFT);
        VBox optionsColumn = new VBox(14, segments, qualityRow, audioRow);
        VBox left = new VBox(14, optionsColumn, playlistOptionsRow);

        VBox checks = new VBox(10, thumbnailCheck, metadataCheck);
        checks.setAlignment(Pos.TOP_LEFT);

        HBox card = new HBox(24, left, checks);
        HBox.setHgrow(left, Priority.ALWAYS);
        return card("Opcoes de download", card);
    }

    private Label limitLabel() {
        Label label = new Label("Limite de itens (0 = todos)");
        label.getStyleClass().add("field-label");
        return label;
    }

    private Region buildOutputCard() {
        outputField.setEditable(false);
        outputField.getStyleClass().add("url-field");
        HBox.setHgrow(outputField, Priority.ALWAYS);
        chooseFolderButton.setGraphic(Icons.of(Icons.FOLDER, 16, "button-icon"));
        chooseFolderButton.getStyleClass().add("ghost-button");
        chooseFolderButton.setOnAction(event -> chooseDirectory());
        HBox row = new HBox(10, outputField, chooseFolderButton);
        row.setAlignment(Pos.CENTER);
        return card("Pasta de destino", row);
    }

    private Region buildActionCard() {
        downloadButton.setGraphic(Icons.of(Icons.DOWNLOAD, 16, "button-icon"));
        downloadButton.getStyleClass().add("primary-button");
        downloadButton.setDisable(true);
        cancelButton.getStyleClass().add("ghost-button");
        cancelButton.setDisable(true);

        HBox buttons = new HBox(10, downloadButton, cancelButton);
        buttons.setAlignment(Pos.CENTER_LEFT);

        progressBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(progressBar, Priority.ALWAYS);

        statusLabel.getStyleClass().add("status-line");
        detailLabel.getStyleClass().add("detail-line");

        VBox box = new VBox(10, buttons, progressBar, statusLabel, detailLabel);
        return card("Progresso", box);
    }

    private Region buildPreviewCard() {
        previewImage.setFitWidth(140);
        previewImage.setFitHeight(79);
        previewImage.setPreserveRatio(true);
        previewTitle.getStyleClass().add("preview-title");
        previewSubtitle.getStyleClass().add("preview-subtitle");
        VBox imageBox = new VBox(previewImage);
        imageBox.getStyleClass().add("preview-thumb");
        imageBox.setAlignment(Pos.CENTER);

        VBox text = new VBox(4, previewTitle, previewSubtitle);
        text.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(text, Priority.ALWAYS);

        HBox header = new HBox(16, imageBox, text);
        header.setAlignment(Pos.CENTER_LEFT);

        playlistItems.getStyleClass().add("playlist-preview-list");
        playlistItems.setVisible(false);
        playlistItems.setManaged(false);
        playlistItems.setPrefHeight(260);
        playlistItems.setCellFactory(list -> new ListCell<PlaylistEntry>() {
            private final CheckBox checkBox = new CheckBox();
            private final Label indexLabel = new Label();
            private final Label titleLabel = new Label();
            private final Label statusLabel = new Label();
            private final Label durationLabel = new Label();
            private final HBox row = new HBox(10);
            private javafx.beans.property.StringProperty boundStatus;

            {
                indexLabel.getStyleClass().add("playlist-item-index");
                indexLabel.setMinWidth(32);
                titleLabel.getStyleClass().add("playlist-item-title");
                statusLabel.getStyleClass().add("playlist-item-status");
                durationLabel.getStyleClass().add("playlist-item-duration");
                HBox.setHgrow(titleLabel, Priority.ALWAYS);
                titleLabel.setMaxWidth(Double.MAX_VALUE);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getChildren().addAll(checkBox, indexLabel, titleLabel, statusLabel, durationLabel);

                checkBox.setOnAction(event -> {
                    PlaylistEntry item = getItem();
                    if (item != null) {
                        item.selectedProperty().set(checkBox.isSelected());
                        updatePlaylistSelectionLabel();
                    }
                });
            }

            @Override
            protected void updateItem(PlaylistEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (boundStatus != null) {
                    statusLabel.textProperty().unbind();
                    boundStatus = null;
                }
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                checkBox.setSelected(item.selectedProperty().get());
                VideoMetadata video = item.video();
                indexLabel.setText(String.valueOf(item.index()));
                titleLabel.setText(video.title());
                durationLabel.setText(video.duration().isZero() ? "" : video.formattedDuration());
                boundStatus = item.statusProperty();
                statusLabel.textProperty().bind(boundStatus);
                boolean showStatus = boundStatus.get() != null && !boundStatus.get().trim().isEmpty();
                statusLabel.setVisible(showStatus);
                statusLabel.setManaged(showStatus);
                boundStatus.addListener((obs, o, n) -> {
                    boolean show = n != null && !n.trim().isEmpty();
                    statusLabel.setVisible(show);
                    statusLabel.setManaged(show);
                });
                setText(null);
                setGraphic(row);
            }
        });

        logArea.setEditable(false);
        logArea.setPrefHeight(120);
        logArea.getStyleClass().add("log-area");

        previewBox.getChildren().addAll(header, playlistItems);
        VBox box = new VBox(14, previewBox, logArea);
        return card("Midia analisada", box);
    }

    private VBox labeled(Label label, Region control) {
        label.getStyleClass().add("field-label");
        VBox box = new VBox(4, label, control);
        return box;
    }

    private VBox card(String title, Region body) {
        Label header = new Label(title);
        header.getStyleClass().add("section-title");
        VBox box = new VBox(12, header, body);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(18));
        return box;
    }

    // ------------------------------------------------------------- comportamento ----

    private void wire() {
        analyzeButton.setOnAction(event -> analyze());
        urlField.setOnAction(event -> analyze());
        downloadButton.setOnAction(event -> startDownload());
        cancelButton.setOnAction(event -> context.infrastructure().downloader().cancel());

        mediaGroup.selectedToggleProperty().addListener((obs, old, now) -> refreshMediaMode());
        playlistCheck.setOnAction(event -> {
            boolean selected = playlistCheck.isSelected();
            for (PlaylistEntry entry : playlistItems.getItems()) {
                entry.selectedProperty().set(selected);
            }
            updatePlaylistSelectionLabel();
        });
        inspection.addListener((obs, old, now) -> refreshMediaMode());
        refreshMediaMode();
    }

    private void refreshMediaMode() {
        boolean audioOnly = audioToggle.isSelected();
        setVisibleManaged(qualityLabel.getParent(), !audioOnly);
        setVisibleManaged(formatLabel.getParent(), audioOnly);
        setVisibleManaged(bitrateLabel.getParent(), audioOnly);
        boolean playlist = inspection.get() != null && inspection.get().isPlaylist();
        setVisibleManaged(playlistOptionsRow, playlist);
        updatePlaylistSelectionLabel();
    }

    private void setVisibleManaged(javafx.scene.Node node, boolean visible) {
        if (node != null) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private void loadPreferences() {
        outputField.setText(context.outputDirectory().toString());
        context.settings().get(AppContext.KEY_VIDEO_QUALITY).ifPresent(value ->
                parseEnum(VideoQuality.class, value).ifPresent(qualityBox::setValue));
        context.settings().get(AppContext.KEY_AUDIO_FORMAT).ifPresent(value ->
                parseEnum(AudioFormat.class, value).ifPresent(formatBox::setValue));
        if (qualityBox.getValue() == null) {
            qualityBox.setValue(VideoQuality.BEST);
        }
        if (formatBox.getValue() == null) {
            formatBox.setValue(AudioFormat.MP3);
        }
        bitrateBox.setValue(192);
        context.settings().get(AppContext.KEY_AUDIO_BITRATE).ifPresent(value -> {
            try {
                bitrateBox.setValue(Integer.parseInt(value));
            } catch (NumberFormatException ignored) {
                // mantem o padrao
            }
        });
    }

    private <E extends Enum<E>> java.util.Optional<E> parseEnum(Class<E> type, String value) {
        try {
            return java.util.Optional.of(Enum.valueOf(type, value));
        } catch (RuntimeException ex) {
            return java.util.Optional.empty();
        }
    }

    private void chooseDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Escolha a pasta de destino");
        Path current = context.outputDirectory();
        if (java.nio.file.Files.isDirectory(current)) {
            chooser.setInitialDirectory(current.toFile());
        }
        java.io.File selected = chooser.showDialog(getScene() == null ? null : getScene().getWindow());
        if (selected != null) {
            Path directory = selected.toPath();
            context.setOutputDirectory(directory);
            outputField.setText(directory.toString());
        }
    }

    private void analyze() {
        String url = urlField.getText() == null ? "" : urlField.getText().trim();
        if (url.isEmpty()) {
            statusLabel.setText("Informe a URL do video ou da playlist.");
            return;
        }
        if (!context.toolsReady()) {
            statusLabel.setText("yt-dlp nao encontrado. Rode scripts\\bootstrap.ps1.");
            appendLog("yt-dlp nao encontrado no PATH nem em .tools.");
            Toaster.error("yt-dlp nao encontrado. Rode scripts\\bootstrap.ps1 para instalar as ferramentas.");
            return;
        }
        setBusyState(true, "Analisando...");
        setAnalyzing(true);
        Background.run(
                () -> context.infrastructure().inspector().inspect(url),
                this::showInspection,
                error -> {
                    setBusyState(false, "Falha ao analisar a URL.");
                    setAnalyzing(false);
                    appendLog("Erro: " + error.getMessage());
                    Toaster.error("Nao foi possivel analisar a URL.");
                });
    }

    private void setAnalyzing(boolean analyzing) {
        analyzeButton.setGraphic(analyzing ? analyzeSpinner : analyzeIcon);
    }

    /** Cola o link da area de transferencia e ja o analisa. */
    private void pasteFromClipboard() {
        String text = Clipboard.getSystemClipboard().getString();
        if (text == null || text.trim().isEmpty()) {
            statusLabel.setText("A area de transferencia esta vazia.");
            return;
        }
        setUrlAndAnalyze(text.trim());
    }

    /** Define a URL e dispara a analise (usado pelo botao Colar e pelo arrastar-soltar). */
    public void setUrlAndAnalyze(String url) {
        if (url == null || url.trim().isEmpty()) {
            return;
        }
        urlField.setText(url.trim());
        analyze();
    }

    private void showInspection(MediaInspection result) {
        inspection.set(result);
        setAnalyzing(false);
        setBusyState(false, "Pronto para baixar.");
        downloadButton.setDisable(false);
        progressBar.setProgress(0);

        if (result.isPlaylist()) {
            previewTitle.setText(result.playlist().title());
            previewSubtitle.setText(result.playlist().uploader()
                    + "  -  " + result.playlist().itemCount() + " itens");
            previewImage.setImage(null);
            List<PlaylistEntry> entries = new ArrayList<>();
            int index = 1;
            for (VideoMetadata item : result.playlist().items()) {
                PlaylistEntry entry = new PlaylistEntry(index++, item, true);
                if (isAlreadyDownloaded(item)) {
                    entry.statusProperty().set("OK");
                }
                entries.add(entry);
            }
            playlistItems.setItems(FXCollections.observableArrayList(entries));
            setVisibleManaged(playlistItems, true);
            playlistCheck.setSelected(true);
            playlistCheck.setIndeterminate(false);
            updatePlaylistSelectionLabel();
            appendLog("Playlist detectada: " + result.playlist().title()
                    + " (" + result.playlist().itemCount() + " itens). Selecione os que deseja baixar.");
        } else {
            VideoMetadata video = result.video();
            previewTitle.setText(video.title());
            StringBuilder subtitle = new StringBuilder(video.uploader());
            if (!video.duration().isZero()) {
                subtitle.append("  -  ").append(video.formattedDuration());
            }
            if (!video.formattedViews().isEmpty()) {
                subtitle.append("  -  ").append(video.formattedViews());
            }
            previewSubtitle.setText(subtitle.toString());
            loadPreviewImage(video.thumbnailUrl());
            playlistItems.setItems(FXCollections.observableArrayList());
            setVisibleManaged(playlistItems, false);
            playlistCheck.setSelected(false);
            playlistCheck.setIndeterminate(false);
            playlistSelectionLabel.setText("");
            appendLog("Video detectado: " + video.title());
        }
    }

    private void loadPreviewImage(String url) {
        if (url == null || url.trim().isEmpty()) {
            previewImage.setImage(null);
            return;
        }
        try {
            previewImage.setImage(new Image(url, 140, 79, true, true, true));
        } catch (RuntimeException ex) {
            previewImage.setImage(null);
        }
    }

    private DownloadRequest buildRequest() {
        MediaType type = audioToggle.isSelected() ? MediaType.AUDIO : MediaType.VIDEO;
        boolean playlist = inspection.get() != null && inspection.get().isPlaylist();
        List<Integer> selectedIndexes = selectedPlaylistIndexes();
        return DownloadRequest.builder(urlField.getText().trim())
                .mediaType(type)
                .videoQuality(qualityBox.getValue())
                .audioFormat(formatBox.getValue())
                .audioBitrateKbps(bitrateBox.getValue() == null ? 192 : bitrateBox.getValue())
                .outputDirectory(resolveDownloadOutputDirectory())
                .includeThumbnail(thumbnailCheck.isSelected())
                .embedMetadata(metadataCheck.isSelected())
                .downloadPlaylist(playlist && !selectedIndexes.isEmpty())
                .playlistLimit(0)
                .playlistItemIndexes(playlist ? selectedIndexes : Collections.emptyList())
                .build();
    }

    private Path resolveDownloadOutputDirectory() {
        Path base = Paths.get(outputField.getText().trim());
        MediaInspection current = inspection.get();
        if (current == null || !current.isPlaylist()) {
            return base;
        }
        return base.resolve(sanitizeFolderName(current.playlist().title()));
    }

    private static String sanitizeFolderName(String name) {
        String value = name == null ? "" : name.trim();
        value = value.replaceAll("[\\\\/:*?\"<>|]", "_");
        value = value.replaceAll("\\p{Cntrl}", "").trim();
        while (value.endsWith(".") || value.endsWith(" ")) {
            value = value.substring(0, value.length() - 1).trim();
        }
        if (value.isEmpty()) {
            value = "Playlist";
        }
        if (value.length() > 120) {
            value = value.substring(0, 120).trim();
        }
        if (value.isEmpty()) {
            value = "Playlist";
        }
        return value;
    }

    private List<Integer> selectedPlaylistIndexes() {
        List<Integer> indexes = new ArrayList<>();
        for (PlaylistEntry entry : playlistItems.getItems()) {
            if (entry.selectedProperty().get()) {
                indexes.add(entry.index());
            }
        }
        return indexes;
    }

    private void setAllPlaylistSelected(boolean selected) {
        for (PlaylistEntry entry : playlistItems.getItems()) {
            entry.selectedProperty().set(selected);
        }
        playlistItems.refresh();
        updatePlaylistSelectionLabel();
    }

    private void updatePlaylistSelectionLabel() {
        int total = playlistItems.getItems().size();
        if (total == 0 || inspection.get() == null || !inspection.get().isPlaylist()) {
            playlistSelectionLabel.setText("");
            return;
        }
        int selected = selectedPlaylistIndexes().size();
        playlistSelectionLabel.setText(selected + " de " + total + " selecionado(s)");
        if (selected == 0) {
            playlistCheck.setIndeterminate(false);
            playlistCheck.setSelected(false);
        } else if (selected == total) {
            playlistCheck.setIndeterminate(false);
            playlistCheck.setSelected(true);
        } else {
            playlistCheck.setIndeterminate(true);
        }
    }

    public void startDownload() {
        if (urlField.getText() == null || urlField.getText().trim().isEmpty()) {
            statusLabel.setText("Informe a URL antes de baixar.");
            return;
        }
        if (inspection.get() != null && inspection.get().isPlaylist() && selectedPlaylistIndexes().isEmpty()) {
            statusLabel.setText("Selecione ao menos um item da playlist para baixar.");
            return;
        }
        DownloadRequest request = buildRequest();
        persistPreferences(request);
        plannedTotal = plannedTotalForRequest(request);
        completedItems = 0;
        currentItemIndex = 0;
        targetPlaylist = ensureTargetPlaylistForCurrentInspection();
        if (targetPlaylist != null) {
            appendLog("Playlist do app: " + targetPlaylist.name() + " (destino: " + request.outputDirectory() + ")");
        }
        setBusyState(true, plannedTotal > 1 ? "Iniciando download de " + plannedTotal + " itens..." : "Iniciando o download...");
        cancelButton.setDisable(false);
        downloadButton.setDisable(true);
        progressBar.setProgress(0);
        detailLabel.setText(plannedTotal > 1 ? "0 de " + plannedTotal + " itens concluidos (0%)" : "0%");

        Background.run(
                () -> context.infrastructure().downloader().download(request, this::handleProgress),
                this::onFinished,
                error -> {
                    setBusyState(false, "Falha no download.");
                    appendLog("Erro: " + error.getMessage());
                    cancelButton.setDisable(true);
                    downloadButton.setDisable(inspection.get() == null);
                    Toaster.error("Falha no download. Veja os detalhes no log.");
                });
    }

    private int plannedTotalForRequest(DownloadRequest request) {
        if (inspection.get() != null && inspection.get().isPlaylist()) {
            int selected = selectedPlaylistIndexes().size();
            return selected > 0 ? selected : inspection.get().playlist().itemCount();
        }
        return 1;
    }

    private void persistPreferences(DownloadRequest request) {
        context.settings().put(AppContext.KEY_VIDEO_QUALITY, request.videoQuality().name());
        context.settings().put(AppContext.KEY_AUDIO_FORMAT, request.audioFormat().name());
        context.settings().put(AppContext.KEY_AUDIO_BITRATE, String.valueOf(request.audioBitrateKbps()));
    }

    private void handleProgress(DownloadProgress progress) {
        Platform.runLater(() -> updateProgress(progress));
    }

    private void updateProgress(DownloadProgress progress) {
        int total = plannedTotal > 0 ? plannedTotal : Math.max(progress.itemCount(), 0);
        if (progress.itemIndex() > 0) {
            currentItemIndex = Math.max(currentItemIndex, progress.itemIndex());
        }
        if (progress.stage() == DownloadProgress.Stage.COMPLETED || progress.stage() == DownloadProgress.Stage.SKIPPED) {
            if (progress.itemIndex() > 0) {
                completedItemIndexes.add(Integer.valueOf(progress.itemIndex()));
                completedItems = completedItemIndexes.size();
            } else {
                completedItems = total > 0 ? Math.min(total, completedItems + 1) : (completedItems + 1);
            }
        } else if (progress.stage() == DownloadProgress.Stage.FAILED && progress.itemIndex() > 0) {
            failedItemIndexes.add(Integer.valueOf(progress.itemIndex()));
            failedItems = failedItemIndexes.size();
        }

        double overall = computeOverallProgress(progress, total);
        if (overall >= 0) {
            progressBar.setProgress(Math.max(0, Math.min(1, overall)));
        } else if (progress.stage() == DownloadProgress.Stage.POST_PROCESSING
                || progress.stage() == DownloadProgress.Stage.DOWNLOADING
                || progress.stage() == DownloadProgress.Stage.STARTING) {
            // keeps the UI visibly moving when yt-dlp does not provide numeric %
            progressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        }

        markPlaylistItemStatus(progress);

        String prefix = (progress.itemIndex() > 0 && total > 0)
                ? "[" + progress.itemIndex() + "/" + total + "] " : "";
        switch (progress.stage()) {
            case STARTING:
                statusLabel.setText(prefix + (total > 1 ? "Iniciando item..." : "Iniciando..."));
                break;
            case DOWNLOADING:
                statusLabel.setText(prefix + "Baixando"
                        + (progress.itemTitle().trim().isEmpty() ? "" : ": " + progress.itemTitle()));
                break;
            case POST_PROCESSING:
                statusLabel.setText(prefix + "Processando arquivo...");
                break;
            case COMPLETED:
                statusLabel.setText(prefix + "Concluido");
                break;
            case SKIPPED:
                statusLabel.setText(prefix + "Item ignorado");
                break;
            case FAILED:
                statusLabel.setText(prefix + "Falhou");
                break;
            default:
                break;
        }

        StringBuilder detail = new StringBuilder();
        if (total > 1) {
            int shownCompleted = Math.min(completedItems, total);
            detail.append(shownCompleted).append(" de ").append(total).append(" itens concluidos");
            if (overall >= 0) {
                detail.append(" (").append(String.format("%.1f%%", overall * 100d)).append(")");
            } else {
                detail.append(" (calculando...)");
            }
            if (progress.hasKnownPercentage()) {
                detail.append("   | item atual ").append(String.format("%.1f%%", progress.percentage()));
            } else if (progress.stage() == DownloadProgress.Stage.DOWNLOADING || progress.stage() == DownloadProgress.Stage.POST_PROCESSING) {
                detail.append("   | processando...");
            }
        } else if (progress.hasKnownPercentage()) {
            detail.append(String.format("%.1f%%", progress.percentage()));
        } else if (progress.stage() == DownloadProgress.Stage.DOWNLOADING || progress.stage() == DownloadProgress.Stage.POST_PROCESSING) {
            detail.append("Processando...");
        }
        if (progress.speedBytesPerSecond() > 0) {
            if (detail.length() > 0) detail.append("   ");
            detail.append(TimeTextProxy.formatSpeed(progress.speedBytesPerSecond()));
        }
        if (progress.etaSeconds() > 0) {
            if (detail.length() > 0) detail.append("   ETA ");
            else detail.append("ETA ");
            detail.append(TimeTextProxy.formatSeconds(progress.etaSeconds()));
        }
        detailLabel.setText(detail.toString());

        if (!progress.message().trim().isEmpty()) {
            appendLog(progress.message());
        }
    }

    private double computeOverallProgress(DownloadProgress progress, int total) {
        if (total <= 0) {
            return progress.hasKnownPercentage() ? progress.percentage() / 100d : -1;
        }
        double itemFraction = 0;
        if (progress.stage() == DownloadProgress.Stage.COMPLETED || progress.stage() == DownloadProgress.Stage.SKIPPED) {
            itemFraction = 0; // already counted in completedItems
        } else if (progress.stage() == DownloadProgress.Stage.POST_PROCESSING) {
            itemFraction = 0.90;
        } else if (progress.hasKnownPercentage()) {
            itemFraction = Math.max(0, Math.min(1, progress.percentage() / 100d));
        } else if (progress.stage() == DownloadProgress.Stage.DOWNLOADING || progress.stage() == DownloadProgress.Stage.STARTING) {
            itemFraction = 0.10; // unknown %, but active (shows movement)
        } else {
            // no signal; fall back to completed/total
            itemFraction = 0;
        }

        int done = Math.max(0, Math.min(total, completedItems));
        // when active on a not-yet-counted item, add current item fraction
        double overall = (done + (itemFraction >= 1 ? 0 : itemFraction)) / (double) total;
        // if this event itself is a completion and we already incremented done, overall is done/total
        if (progress.stage() == DownloadProgress.Stage.COMPLETED || progress.stage() == DownloadProgress.Stage.SKIPPED) {
            overall = done / (double) total;
        }
        if (overall < 0) return 0;
        if (overall > 1) return 1;
        return overall;
    }

    private boolean isAlreadyDownloaded(VideoMetadata video) {
        if (video == null) {
            return false;
        }
        String id = video.id();
        if (id == null || id.trim().isEmpty()) {
            return false;
        }
        String marker = "[" + id.trim() + "]";
        for (com.ytdown.domain.model.MediaTrack track : context.library().tracks()) {
            if (track == null || track.filePath() == null) {
                continue;
            }
            Path fileName = track.filePath().getFileName();
            if (fileName != null && fileName.toString().contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private void markPlaylistItemStatus(DownloadProgress progress) {
        if (inspection.get() == null || !inspection.get().isPlaylist()) {
            return;
        }
        int idx = progress.itemIndex();
        if (idx <= 0) {
            return;
        }
        // When downloading selected playlist items, yt-dlp may report relative item index (1..N selected).
        // Map relative -> actual playlist index for UI status.
        int actualIndex = idx;
        java.util.List<Integer> selected = selectedPlaylistIndexes();
        int total = plannedTotal > 0 ? plannedTotal : Math.max(progress.itemCount(), 0);
        if (!selected.isEmpty() && total == selected.size() && idx >= 1 && idx <= selected.size()) {
            actualIndex = selected.get(idx - 1).intValue();
        }
        for (PlaylistEntry entry : playlistItems.getItems()) {
            if (entry.index() == actualIndex) {
                if (progress.stage() == DownloadProgress.Stage.COMPLETED) {
                    entry.statusProperty().set("OK");
                } else if (progress.stage() == DownloadProgress.Stage.SKIPPED) {
                    entry.statusProperty().set("OK");
                } else if (progress.stage() == DownloadProgress.Stage.FAILED) {
                    entry.statusProperty().set("Falhou");
                } else if (progress.stage() == DownloadProgress.Stage.POST_PROCESSING) {
                    entry.statusProperty().set("Processando");
                } else if (progress.stage() == DownloadProgress.Stage.DOWNLOADING || progress.stage() == DownloadProgress.Stage.STARTING) {
                    entry.statusProperty().set("Baixando");
                }
                playlistItems.refresh();
                break;
            }
        }
    }

    private void resetPlaylistEntryStatuses() {
        for (PlaylistEntry entry : playlistItems.getItems()) {
            entry.statusProperty().set("");
        }
        playlistItems.refresh();
    }

    private Playlist ensureTargetPlaylistForCurrentInspection() {
        MediaInspection current = inspection.get();
        if (current == null || !current.isPlaylist()) {
            return null;
        }
        try {
            return context.library().ensurePlaylist(sanitizeFolderName(current.playlist().title()));
        } catch (Exception e) {
            appendLog("Aviso: nao foi possivel criar/salvar a playlist no app: " + e.getMessage());
            return null;
        }
    }

    private void onFinished(java.util.List<DownloadResult> results) {
        setBusyState(false, "Download finalizado.");
        cancelButton.setDisable(true);
        downloadButton.setDisable(false);
        progressBar.setProgress(1);

        int ok = 0;
        int failed = 0;
        for (DownloadResult result : results) {
            if (result.success()) {
                ok++;
                com.ytdown.domain.model.MediaTrack saved = context.library().registerDownload(result, artistFor(result), durationFor(result));
                if (saved != null && targetPlaylist != null) {
                    context.library().addToPlaylist(targetPlaylist, saved);
                }
                appendLog("OK: " + result.title() + " -> " + result.filePath());
            } else {
                failed++;
                appendLog("Falhou: " + result.title() + " (" + result.errorMessage() + ")");
            }
        }
        int total = plannedTotal > 0 ? plannedTotal : results.size();
        int processed = Math.min(total, completedItems + failedItems);
        int skipped = Math.max(0, Math.min(total, completedItems) - ok);
        int ignored = Math.max(0, total - processed);
        String playlistMsg = (targetPlaylist != null ? " Playlist: " + targetPlaylist.name() + "." : "");
        statusLabel.setText(ok + " baixado(s) e adicionado(s) a biblioteca, " + skipped + " ja existente(s)/ignorado(s), "
                + failed + " falha(s), " + ignored + " nao processado(s)." + playlistMsg);
        detailLabel.setText(processed + " de " + total + " itens processados"
                + (ignored > 0 ? " (" + ignored + " restantes)" : " (100%)"));

        if (failed == 0 && ok > 0) {
            Toaster.success(ok + " faixa(s) adicionada(s) a biblioteca.");
        } else if (ok == 0 && failed > 0) {
            Toaster.error("Nenhuma faixa foi baixada. Veja os detalhes no log.");
        } else if (ok > 0) {
            Toaster.info(ok + " baixada(s), " + failed + " com falha.");
        }
    }

    private String artistFor(DownloadResult result) {
        MediaInspection current = inspection.get();
        if (current == null) {
            return "Desconhecido";
        }
        if (current.isPlaylist()) {
            return current.playlist().uploader();
        }
        return current.video().uploader();
    }

    private Duration durationFor(DownloadResult result) {
        MediaInspection current = inspection.get();
        if (current != null && !current.isPlaylist()) {
            return current.video().duration();
        }
        if (current != null && current.isPlaylist()) {
            for (VideoMetadata item : current.playlist().items()) {
                if (item.id() != null && item.id().equals(result.videoId())) {
                    return item.duration();
                }
            }
        }
        return Duration.ZERO;
    }

    private void reset() {
        urlField.clear();
        inspection.set(null);
        targetPlaylist = null;
        playlistItems.setItems(FXCollections.observableArrayList());
        setVisibleManaged(playlistItems, false);
        playlistCheck.setSelected(false);
        playlistCheck.setIndeterminate(false);
        playlistSelectionLabel.setText("");
        previewTitle.setText("Nenhuma midia analisada");
        previewSubtitle.setText("");
        previewImage.setImage(null);
        progressBar.setProgress(0);
        statusLabel.setText("Informe uma URL para comecar.");
        detailLabel.setText("");
        logArea.clear();
        downloadButton.setDisable(true);
    }

    private void setBusyState(boolean value, String status) {
        this.busy = value;
        statusLabel.setText(status);
        analyzeButton.setDisable(value);
        clearButton.setDisable(value);
        cancelButton.setDisable(!value);
        if (value) {
            downloadButton.setDisable(true);
        }
    }

    private void appendLog(String line) {
        if (line == null || line.trim().isEmpty()) {
            return;
        }
        logArea.appendText(line + System.lineSeparator());
    }

    /** Exibe um aviso vindo de outra parte do app (ex.: ferramentas ausentes). */
    public void warn(String message) {
        statusLabel.setText(message);
        appendLog(message);
        Toaster.error(message);
    }

    private static final class PlaylistEntry {
        private final int index;
        private final VideoMetadata video;
        private final BooleanProperty selected;
        private final javafx.beans.property.StringProperty status;

        private PlaylistEntry(int index, VideoMetadata video, boolean selected) {
            this.index = index;
            this.video = video;
            this.selected = new SimpleBooleanProperty(selected);
            this.status = new javafx.beans.property.SimpleStringProperty("");
        }

        private int index() {
            return index;
        }

        private VideoMetadata video() {
            return video;
        }

        private BooleanProperty selectedProperty() {
            return selected;
        }

        private javafx.beans.property.StringProperty statusProperty() {
            return status;
        }
    }
}
