package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.component.Toaster;
import com.ytdown.domain.model.MediaType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import java.io.File;
import java.nio.file.Path;

/**
 * Tela de configuracoes: pasta de destino, reproducao, dados locais,
 * ferramentas e informacoes do aplicativo.
 */
public final class SettingsView extends BorderPane {

    private final AppContext context;
    private final TextField outputField = new TextField();
    private final Slider volumeSlider = new Slider(0, 1, 0.8);
    private final Label volumeLabel = new Label();
    private final CheckBox muteCheck = new CheckBox("Silenciar");

    public SettingsView(AppContext context) {
        this.context = context;
        getStyleClass().add("page");
        setTop(buildHeader());
        setCenter(buildBody());
    }

    private Region buildHeader() {
        Label title = new Label("Configuracoes");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Preferencias do aplicativo, armazenamento e ferramentas");
        subtitle.getStyleClass().add("page-subtitle");
        VBox header = new VBox(2, title, subtitle);
        header.setPadding(new Insets(24, 24, 8, 24));
        return header;
    }

    private Region buildBody() {
        VBox content = new VBox(16,
                downloadCard(),
                playbackCard(),
                libraryCard(),
                toolsCard(),
                appearanceCard(),
                aboutCard());
        content.setPadding(new Insets(8, 24, 24, 24));

        ScrollPane scroll = new ScrollPane(content);
        scroll.getStyleClass().add("page-scroll");
        scroll.setFitToWidth(true);
        return scroll;
    }

    private Region downloadCard() {
        outputField.setText(context.outputDirectory().toString());
        outputField.setEditable(false);
        outputField.getStyleClass().add("url-field");
        HBox.setHgrow(outputField, Priority.ALWAYS);
        Button choose = new Button("Escolher");
        choose.setGraphic(Icons.of(Icons.FOLDER, 16, "button-icon"));
        choose.getStyleClass().add("ghost-button");
        choose.setOnAction(event -> chooseOutputDirectory());
        HBox row = new HBox(10, outputField, choose);
        row.setAlignment(Pos.CENTER);

        Label hint = new Label("Os arquivos baixados e as subpastas de playlist sao salvos nesta pasta.");
        hint.getStyleClass().add("detail-line");
        return card("Downloads", row, hint);
    }

    private Region playbackCard() {
        volumeSlider.getStyleClass().add("progress-slider-overlay");
        volumeSlider.setPrefWidth(260);
        volumeSlider.setValue(context.player().volumeProperty().get());
        updateVolumeLabel(volumeSlider.getValue());
        volumeSlider.valueProperty().addListener((obs, old, now) -> {
            context.player().setVolume(now.doubleValue());
            updateVolumeLabel(now.doubleValue());
        });
        context.player().volumeProperty().addListener((obs, old, now) -> {
            if (Math.abs(volumeSlider.getValue() - now.doubleValue()) > 0.001) {
                volumeSlider.setValue(now.doubleValue());
            }
        });

        muteCheck.setSelected(context.player().mutedProperty().get());
        muteCheck.setOnAction(event -> context.player().setMuted(muteCheck.isSelected()));
        context.player().mutedProperty().addListener((obs, old, now) -> muteCheck.setSelected(now));

        HBox row = new HBox(12, new Label("Volume"), volumeSlider, volumeLabel, muteCheck);
        row.setAlignment(Pos.CENTER_LEFT);
        return card("Reproducao", row);
    }

    private void updateVolumeLabel(double value) {
        volumeLabel.setText(Math.round(value * 100) + "%");
        volumeLabel.getStyleClass().add("time-label");
    }

    private Region libraryCard() {
        int videos = 0;
        for (com.ytdown.domain.model.MediaTrack track : context.library().tracks()) {
            if (track.mediaType() == MediaType.VIDEO) {
                videos++;
            }
        }
        int total = context.library().tracks().size();
        Label summary = new Label(total + " midia(s) na biblioteca  -  "
                + (total - videos) + " musica(s)  -  " + videos + " video(s)  -  "
                + context.library().playlists().size() + " playlist(s)");
        summary.getStyleClass().add("detail-line");

        TextField dataField = new TextField(context.dataDirectory().toString());
        dataField.setEditable(false);
        dataField.getStyleClass().add("url-field");
        HBox.setHgrow(dataField, Priority.ALWAYS);
        Button open = new Button("Abrir pasta");
        open.setGraphic(Icons.of(Icons.FOLDER, 16, "button-icon"));
        open.getStyleClass().add("ghost-button");
        open.setOnAction(event -> openFolder(context.dataDirectory()));
        HBox row = new HBox(10, dataField, open);
        row.setAlignment(Pos.CENTER);
        return card("Biblioteca e armazenamento", summary, row);
    }

    private Region toolsCard() {
        boolean ytDlp = context.infrastructure().tools().isReady();
        boolean ffmpeg = context.infrastructure().tools().isFfmpegAvailable();
        Label yt = new Label((ytDlp ? "OK  " : "X  ") + "yt-dlp");
        yt.getStyleClass().add(ytDlp ? "tool-ok" : "tool-missing");
        Label ff = new Label((ffmpeg ? "OK  " : "X  ") + "ffmpeg");
        ff.getStyleClass().add(ffmpeg ? "tool-ok" : "tool-missing");
        Label hint = new Label("Se faltar alguma ferramenta, execute scripts\\bootstrap.ps1 na pasta do projeto.");
        hint.getStyleClass().add("detail-line");
        HBox row = new HBox(16, yt, ff);
        row.setAlignment(Pos.CENTER_LEFT);
        return card("Ferramentas externas", row, hint);
    }

    private Region appearanceCard() {
        HBox palette = new HBox(10,
                swatch("#111111", "Fundo"),
                swatch("#292929", "Superficie"),
                swatch("#FACC15", "Destaque"));
        palette.setAlignment(Pos.CENTER_LEFT);
        return card("Aparencia", palette);
    }

    private Region swatch(String color, String name) {
        Region dot = new Region();
        dot.setMinSize(22, 22);
        dot.setPrefSize(22, 22);
        dot.setMaxSize(22, 22);
        dot.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 999;"
                + (color.equals("#FACC15") ? "" : " -fx-border-color: #3a3a3a; -fx-border-radius: 999;"));
        Label label = new Label(name);
        label.getStyleClass().add("detail-line");
        HBox box = new HBox(6, dot, label);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private Region aboutCard() {
        Label about = new Label("YT Download 1.0.0  -  Java 8 + JavaFX  -  reprodução e downloads locais.");
        about.getStyleClass().add("detail-line");
        return card("Sobre", about);
    }

    private Region card(String title, Node... nodes) {
        Label header = new Label(title);
        header.getStyleClass().add("section-title");
        VBox box = new VBox(10);
        box.getChildren().add(header);
        box.getChildren().addAll(nodes);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));
        return box;
    }

    private void chooseOutputDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Escolha a pasta de destino dos downloads");
        Path current = context.outputDirectory();
        if (java.nio.file.Files.isDirectory(current)) {
            chooser.setInitialDirectory(current.toFile());
        }
        File selected = chooser.showDialog(getScene() == null ? null : getScene().getWindow());
        if (selected == null) {
            return;
        }
        Path directory = selected.toPath();
        context.setOutputDirectory(directory);
        outputField.setText(directory.toString());
        Toaster.success("Pasta de destino atualizada.");
    }

    private void openFolder(Path folder) {
        try {
            java.awt.Desktop.getDesktop().open(folder.toFile());
        } catch (Exception ex) {
            Toaster.error("Nao foi possivel abrir a pasta: " + folder);
        }
    }
}
