package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.ui.Icons;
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
import javafx.beans.property.ObjectProperty;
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
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import java.nio.file.Path;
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

    private final ToggleGroup mediaGroup = new ToggleGroup();
    private final ToggleButton videoToggle = new ToggleButton("Video");
    private final ToggleButton audioToggle = new ToggleButton("Somente audio");
    private final ComboBox<VideoQuality> qualityBox = new ComboBox<>();
    private final ComboBox<AudioFormat> formatBox = new ComboBox<>();
    private final ComboBox<Integer> bitrateBox = new ComboBox<>();
    private final Label qualityLabel = new Label("Qualidade");
    private final Label formatLabel = new Label("Formato do audio");
    private final Label bitrateLabel = new Label("Bitrate (kbps)");

    private final CheckBox playlistCheck = new CheckBox("Baixar a playlist inteira");
    private final Spinner<Integer> playlistLimit = new Spinner<>(0, 5000, 0, 1);
    private final CheckBox thumbnailCheck = new CheckBox("Baixar a capa (miniatura)");
    private final CheckBox metadataCheck = new CheckBox("Gravar titulo e autor no arquivo");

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
    private final ListView<VideoMetadata> playlistItems = new ListView<>();
    private final VBox previewBox = new VBox(12);

    private final ObjectProperty<MediaInspection> inspection = new SimpleObjectProperty<>();
    private boolean busy;

    public DownloadView(AppContext context) {
        this.context = context;
        getStyleClass().add("page");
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
        analyzeButton.setGraphic(Icons.of(Icons.SEARCH, 16, "button-icon"));
        analyzeButton.getStyleClass().add("primary-button");
        clearButton.setGraphic(Icons.of(Icons.TRASH, 16, "button-icon"));
        clearButton.getStyleClass().add("ghost-button");
        clearButton.setOnAction(event -> reset());

        HBox urlRow = new HBox(10, urlField, analyzeButton, clearButton);
        urlRow.setAlignment(Pos.CENTER);

        VBox content = new VBox(18,
                urlRow,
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

        VBox optionsColumn = new VBox(14, segments, qualityRow, audioRow);
        VBox left = new VBox(14,
                optionsColumn,
                new HBox(14, playlistCheck, labeled(limitLabel(), playlistLimit)));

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

        playlistItems.setVisible(false);
        playlistItems.setManaged(false);
        playlistItems.setPrefHeight(220);
        playlistItems.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(VideoMetadata item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    return;
                }
                setText((getIndex() + 1) + ". " + item.title()
                        + (item.duration().isZero() ? "" : "  (" + item.formattedDuration() + ")"));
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
        refreshMediaMode();
    }

    private void refreshMediaMode() {
        boolean audioOnly = audioToggle.isSelected();
        setVisibleManaged(qualityLabel.getParent(), !audioOnly);
        setVisibleManaged(formatLabel.getParent(), audioOnly);
        setVisibleManaged(bitrateLabel.getParent(), audioOnly);
        playlistLimit.setDisable(busy);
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
            return;
        }
        setBusyState(true, "Analisando...");
        Background.run(
                () -> context.infrastructure().inspector().inspect(url),
                this::showInspection,
                error -> {
                    setBusyState(false, "Falha ao analisar a URL.");
                    appendLog("Erro: " + error.getMessage());
                });
    }

    private void showInspection(MediaInspection result) {
        inspection.set(result);
        setBusyState(false, "Pronto para baixar.");
        downloadButton.setDisable(false);
        progressBar.setProgress(0);

        if (result.isPlaylist()) {
            previewTitle.setText(result.playlist().title());
            previewSubtitle.setText(result.playlist().uploader()
                    + "  -  " + result.playlist().itemCount() + " itens");
            previewImage.setImage(null);
            playlistItems.setItems(FXCollections.observableArrayList(result.playlist().items()));
            setVisibleManaged(playlistItems, true);
            playlistCheck.setSelected(true);
            setVisibleManaged(playlistCheck.getParent(), true);
            appendLog("Playlist detectada: " + result.playlist().title()
                    + " (" + result.playlist().itemCount() + " itens)");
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
            setVisibleManaged(playlistCheck.getParent(), false);
            appendLog("Video detectado: " + video.title());
        }
    }

    private void loadPreviewImage(String url) {
        if (url == null || url.isBlank()) {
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
        return DownloadRequest.builder(urlField.getText().trim())
                .mediaType(type)
                .videoQuality(qualityBox.getValue())
                .audioFormat(formatBox.getValue())
                .audioBitrateKbps(bitrateBox.getValue() == null ? 192 : bitrateBox.getValue())
                .outputDirectory(Path.of(outputField.getText()))
                .includeThumbnail(thumbnailCheck.isSelected())
                .embedMetadata(metadataCheck.isSelected())
                .downloadPlaylist(playlist && playlistCheck.isSelected())
                .playlistLimit(playlistLimit.getValue() == null ? 0 : playlistLimit.getValue())
                .build();
    }

    private void startDownload() {
        if (urlField.getText() == null || urlField.getText().isBlank()) {
            statusLabel.setText("Informe a URL antes de baixar.");
            return;
        }
        DownloadRequest request = buildRequest();
        persistPreferences(request);
        setBusyState(true, "Iniciando o download...");
        cancelButton.setDisable(false);
        downloadButton.setDisable(true);
        progressBar.setProgress(0);

        Background.run(
                () -> context.infrastructure().downloader().download(request, this::handleProgress),
                this::onFinished,
                error -> {
                    setBusyState(false, "Falha no download.");
                    appendLog("Erro: " + error.getMessage());
                    cancelButton.setDisable(true);
                    downloadButton.setDisable(inspection.get() == null);
                });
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
        if (progress.hasKnownPercentage()) {
            progressBar.setProgress(progress.percentage() / 100d);
        } else if (progress.stage() == DownloadProgress.Stage.POST_PROCESSING) {
            progressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        }

        String prefix = progress.itemIndex() > 0 && progress.itemCount() > 0
                ? "[" + progress.itemIndex() + "/" + progress.itemCount() + "] " : "";
        switch (progress.stage()) {
            case STARTING -> statusLabel.setText("Iniciando...");
            case DOWNLOADING -> statusLabel.setText(prefix + "Baixando"
                    + (progress.itemTitle().isBlank() ? "" : ": " + progress.itemTitle()));
            case POST_PROCESSING -> statusLabel.setText(prefix + "Processando arquivo...");
            case COMPLETED -> statusLabel.setText(prefix + "Concluido");
            case SKIPPED -> statusLabel.setText(prefix + "Item ignorado");
            case FAILED -> statusLabel.setText(prefix + "Falhou");
        }

        StringBuilder detail = new StringBuilder();
        if (progress.hasKnownPercentage()) {
            detail.append(String.format("%.1f%%", progress.percentage()));
        }
        if (progress.speedBytesPerSecond() > 0) {
            detail.append("   ").append(TimeTextProxy.formatSpeed(progress.speedBytesPerSecond()));
        }
        if (progress.etaSeconds() > 0) {
            detail.append("   ETA ").append(TimeTextProxy.formatSeconds(progress.etaSeconds()));
        }
        detailLabel.setText(detail.toString());

        if (!progress.message().isBlank()) {
            appendLog(progress.message());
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
                context.library().registerDownload(result, artistFor(result), durationFor(result));
                appendLog("OK: " + result.title() + " -> " + result.filePath());
            } else {
                failed++;
                appendLog("Falhou: " + result.title() + " (" + result.errorMessage() + ")");
            }
        }
        statusLabel.setText(ok + " concluido(s), " + failed + " falha(s). "
                + ok + " faixa(s) adicionada(s) a biblioteca.");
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
        if (line == null || line.isBlank()) {
            return;
        }
        logArea.appendText(line + System.lineSeparator());
    }

    /** Exibe um aviso vindo de outra parte do app (ex.: ferramentas ausentes). */
    public void warn(String message) {
        statusLabel.setText(message);
        appendLog(message);
    }
}
