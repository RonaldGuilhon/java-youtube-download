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

        VBox content = new VBox(18,
                new VBox(6, urlRow, hint),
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
        playlistOptionsRow.getChildren().setAll(playlistCheck, playlistSelectionLabel);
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
            {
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
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                checkBox.setSelected(item.selectedProperty().get());
                VideoMetadata video = item.video();
                String text = item.index() + ". " + video.title()
                        + (video.duration().isZero() ? "" : "  (" + video.formattedDuration() + ")");
                checkBox.setText(text);
                setText(null);
                setGraphic(checkBox);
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
                entries.add(new PlaylistEntry(index++, item, true));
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
                .outputDirectory(Paths.get(outputField.getText()))
                .includeThumbnail(thumbnailCheck.isSelected())
                .embedMetadata(metadataCheck.isSelected())
                .downloadPlaylist(playlist && !selectedIndexes.isEmpty())
                .playlistLimit(0)
                .playlistItemIndexes(playlist ? selectedIndexes : Collections.emptyList())
                .build();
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
        setBusyState(true, plannedTotal > 1 ? "Iniciando download de " + plannedTotal + " itens..." : "Iniciando o download...");
        cancelButton.setDisable(false);
        downloadButton.setDisable(true);
        progressBar.setProgress(0);
        detailLabel.setText(plannedTotal > 1 ? "0 de " + plannedTotal + " itens concluídos (0%)" : "0%");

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
        if ((progress.stage() == DownloadProgress.Stage.COMPLETED || progress.stage() == DownloadProgress.Stage.SKIPPED)
                && progress.itemIndex() > 0) {
            completedItems = Math.max(completedItems, progress.itemIndex());
        }

        double overall = computeOverallProgress(progress, total);
        if (overall >= 0) {
            progressBar.setProgress(Math.max(0, Math.min(1, overall)));
        } else if (progress.stage() == DownloadProgress.Stage.POST_PROCESSING) {
            progressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        }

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
            detail.append(shownCompleted).append(" de ").append(total).append(" itens concluídos");
            if (overall >= 0) {
                detail.append(" (").append(String.format("%.1f%%", overall * 100d)).append(")");
            }
            if (progress.hasKnownPercentage()) {
                detail.append("   • item atual ").append(String.format("%.1f%%", progress.percentage()));
            }
        } else if (progress.hasKnownPercentage()) {
            detail.append(String.format("%.1f%%", progress.percentage()));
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
            itemFraction = 1;
        } else if (progress.stage() == DownloadProgress.Stage.POST_PROCESSING) {
            itemFraction = 0.95;
        } else if (progress.hasKnownPercentage()) {
            itemFraction = Math.max(0, Math.min(1, progress.percentage() / 100d));
        } else if (progress.itemIndex() > 0) {
            itemFraction = 0;
        } else {
            return -1;
        }
        int indexBase = progress.itemIndex() > 0 ? progress.itemIndex() - 1 : completedItems;
        return (indexBase + itemFraction) / total;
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
                context.library().registerDownload(result, artistFor(result), durationFor(result));
                appendLog("OK: " + result.title() + " -> " + result.filePath());
            } else {
                failed++;
                appendLog("Falhou: " + result.title() + " (" + result.errorMessage() + ")");
            }
        }
        int total = plannedTotal > 0 ? plannedTotal : results.size();
        int ignored = Math.max(0, total - ok - failed);
        statusLabel.setText(ok + " concluido(s), " + failed + " falha(s), " + ignored + " nao baixado(s)/ignorados. "
                + ok + " faixa(s) adicionada(s) a biblioteca.");
        detailLabel.setText(ok + " de " + total + " itens processados (100%)");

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

        private PlaylistEntry(int index, VideoMetadata video, boolean selected) {
            this.index = index;
            this.video = video;
            this.selected = new SimpleBooleanProperty(selected);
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
    }
}
