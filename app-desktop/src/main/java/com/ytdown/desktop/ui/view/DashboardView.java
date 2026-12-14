package com.ytdown.desktop.ui.view;

import com.ytdown.desktop.AppContext;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.Navigation;
import com.ytdown.desktop.ui.component.TrackCell;
import com.ytdown.domain.model.MediaTrack;
import com.ytdown.domain.model.MediaType;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.IntegerBinding;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Tela inicial: visao geral rapida da biblioteca e atalhos para as acoes
 * mais usadas.
 */
public final class DashboardView extends BorderPane {

    private final AppContext context;
    private final Consumer<Navigation> navigator;
    private final ObservableList<MediaTrack> recent = FXCollections.observableArrayList();

    public DashboardView(AppContext context, Consumer<Navigation> navigator) {
        this.context = context;
        this.navigator = navigator;
        getStyleClass().add("page");
        setTop(buildHeader());
        setCenter(buildBody());
        refreshRecent();
        context.library().tracks().addListener((ListChangeListener<MediaTrack>) change -> refreshRecent());
    }

    private Region buildHeader() {
        Label title = new Label("Inicio");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Visao geral da sua biblioteca e atalhos rapidos");
        subtitle.getStyleClass().add("page-subtitle");
        VBox header = new VBox(2, title, subtitle);
        header.setPadding(new Insets(24, 24, 8, 24));
        return header;
    }

    private Region buildBody() {
        IntegerBinding videoCount = Bindings.createIntegerBinding(() -> {
            int videos = 0;
            for (MediaTrack track : context.library().tracks()) {
                if (track.mediaType() == MediaType.VIDEO) {
                    videos++;
                }
            }
            return videos;
        }, context.library().tracks());
        IntegerBinding audioCount = Bindings.createIntegerBinding(
                () -> context.library().tracks().size() - videoCount.get(),
                context.library().tracks(), videoCount);

        HBox stats = new HBox(14,
                statCard(Icons.MUSIC, audioCount, "musicas"),
                statCard(Icons.VIDEO, videoCount, "videos"),
                statCard(Icons.PLAYLIST, Bindings.size(context.library().playlists()), "playlists"),
                statCard(Icons.QUEUE, Bindings.createIntegerBinding(
                        () -> context.player().queue().size(), context.player().queueVersionProperty()), "na fila"));
        for (Node card : stats.getChildren()) {
            HBox.setHgrow(card, Priority.ALWAYS);
        }

        Button download = quickAction(Icons.DOWNLOAD, "Baixar midia", "Cole um link do YouTube", Navigation.DOWNLOAD);
        Button library = quickAction(Icons.LIBRARY, "Biblioteca", "Busque e organize", Navigation.LIBRARY);
        Button playlists = quickAction(Icons.PLAYLIST, "Playlists", "Suas listas", Navigation.PLAYLISTS);
        Button player = quickAction(Icons.PLAY, "Player", "Continue ouvindo", Navigation.PLAYER);
        HBox actions = new HBox(12, download, library, playlists, player);
        for (Node action : actions.getChildren()) {
            HBox.setHgrow(action, Priority.ALWAYS);
        }

        ListView<MediaTrack> recentList = new ListView<>(recent);
        recentList.getStyleClass().add("track-list");
        recentList.setPrefHeight(250);
        recentList.setPlaceholder(new Label("Nenhuma midia ainda. Baixe ou importe uma pasta."));
        recentList.setCellFactory(view -> {
            TrackCell cell = new TrackCell(context.player(), true, false, this::play);
            return cell;
        });

        VBox content = new VBox(20, stats, actions, card("Adicionadas recentemente", recentList));
        content.setPadding(new Insets(8, 24, 24, 24));

        ScrollPane scroll = new ScrollPane(content);
        scroll.getStyleClass().add("page-scroll");
        scroll.setFitToWidth(true);
        return scroll;
    }

    private Region card(String title, Region body) {
        Label header = new Label(title);
        header.getStyleClass().add("section-title");
        VBox box = new VBox(12, header, body);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));
        return box;
    }

    private Region statCard(String icon, javafx.beans.value.ObservableValue<? extends Number> value, String caption) {
        Region iconView = Icons.of(icon, 20, "stat-icon");
        Label valueLabel = new Label();
        valueLabel.textProperty().bind(Bindings.convert(value));
        valueLabel.getStyleClass().add("stat-value");
        Label captionLabel = new Label(caption);
        captionLabel.getStyleClass().add("stat-caption");
        VBox text = new VBox(2, valueLabel, captionLabel);
        HBox row = new HBox(12, iconView, text);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("stat-card");
        row.setPadding(new Insets(16));
        row.setMinWidth(170);
        return row;
    }

    private Button quickAction(String icon, String title, String caption, Navigation target) {
        Region iconView = Icons.of(icon, 22, "quick-icon");
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("quick-title");
        Label captionLabel = new Label(caption);
        captionLabel.getStyleClass().add("quick-caption");
        VBox text = new VBox(2, titleLabel, captionLabel);
        HBox row = new HBox(12, iconView, text);
        row.setAlignment(Pos.CENTER_LEFT);
        Button button = new Button();
        button.setGraphic(row);
        button.getStyleClass().add("quick-action");
        button.setOnAction(event -> {
            if (navigator != null) {
                navigator.accept(target);
            }
        });
        return button;
    }

    private void refreshRecent() {
        int limit = Math.min(6, context.library().tracks().size());
        recent.setAll(context.library().tracks().subList(0, limit));
    }

    private void play(MediaTrack track) {
        context.player().playTrack(track);
    }
}
