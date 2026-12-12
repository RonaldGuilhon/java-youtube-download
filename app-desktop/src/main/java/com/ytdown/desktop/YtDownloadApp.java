package com.ytdown.desktop;

import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.Navigation;
import com.ytdown.desktop.ui.component.NowPlayingBar;
import com.ytdown.desktop.ui.view.DownloadView;
import com.ytdown.desktop.ui.view.LibraryView;
import com.ytdown.desktop.ui.view.PlayerView;
import com.ytdown.desktop.ui.view.PlaylistsView;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.Map;

/**
 * Janela principal: barra lateral de navegacao, area de conteudo e a barra de
 * reproducao fixa no rodape. Monta o {@link AppContext} no inicio e o libera no fim.
 */
public final class YtDownloadApp extends Application {

    private static final Logger log = LoggerFactory.getLogger(YtDownloadApp.class);

    private AppContext context;
    private final Map<Navigation, Region> views = new EnumMap<>(Navigation.class);
    private final Map<Navigation, Button> navButtons = new EnumMap<>(Navigation.class);
    private final StackPane contentArea = new StackPane();

    private DownloadView downloadView;
    private PlayerView playerView;

    @Override
    public void start(Stage stage) {
        context = AppContext.bootstrap();

        downloadView = new DownloadView(context);
        playerView = new PlayerView(context);
        views.put(Navigation.DOWNLOAD, downloadView);
        views.put(Navigation.PLAYER, playerView);
        views.put(Navigation.LIBRARY, new LibraryView(context));
        views.put(Navigation.PLAYLISTS, new PlaylistsView(context));

        contentArea.getStyleClass().add("content-area");

        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-shell");
        root.setLeft(buildSidebar());
        root.setCenter(contentArea);
        root.setBottom(new NowPlayingBar(context.player()));

        Scene scene = new Scene(root, 1200, 780);
        String css = cssLocation();
        if (css != null) {
            scene.getStylesheets().add(css);
        }

        stage.setTitle("YouTube Downloader");
        stage.setMinWidth(1000);
        stage.setMinHeight(660);
        stage.setScene(scene);
        stage.show();

        select(Navigation.DOWNLOAD);

        if (!context.toolsReady()) {
            downloadView.warn("yt-dlp nao encontrado. Execute scripts\\bootstrap.ps1 para instalar as ferramentas.");
        }
        log.info("Janela iniciada. {}", context.infrastructure().tools().diagnostic());
    }

    private Region buildSidebar() {
        Label logo = new Label("YT Download");
        logo.getStyleClass().add("sidebar-logo");
        Label tagline = new Label("baixe e ouça");
        tagline.getStyleClass().add("sidebar-tagline");
        VBox brand = new VBox(2, logo, tagline);
        brand.setPadding(new Insets(8, 8, 18, 8));

        VBox nav = new VBox(6);
        for (Navigation item : Navigation.values()) {
            Button button = new Button(item.label());
            button.setGraphic(Icons.of(item.icon(), 18, "nav-icon"));
            button.getStyleClass().add("nav-button");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setAlignment(Pos.CENTER_LEFT);
            button.setOnAction(event -> select(item));
            navButtons.put(item, button);
            nav.getChildren().add(button);
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        VBox tools = toolStatusBox();

        VBox sidebar = new VBox(6, brand, nav, spacer, tools);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(230);
        sidebar.setMinWidth(210);
        sidebar.setPadding(new Insets(16, 12, 14, 12));
        return sidebar;
    }

    private VBox toolStatusBox() {
        boolean ready = context.infrastructure().tools().isReady();
        boolean ffmpeg = context.infrastructure().tools().isFfmpegAvailable();

        Label title = new Label("Ferramentas");
        title.getStyleClass().add("sidebar-section");
        Label ytDlp = new Label((ready ? "OK  " : "X  ") + "yt-dlp");
        ytDlp.getStyleClass().add(ready ? "tool-ok" : "tool-missing");
        Label ff = new Label((ffmpeg ? "OK  " : "X  ") + "ffmpeg");
        ff.getStyleClass().add(ffmpeg ? "tool-ok" : "tool-missing");
        HBox header = new HBox(6, title);
        return new VBox(6, header, ytDlp, ff);
    }

    private void select(Navigation item) {
        Region view = views.get(item);
        if (view == null) {
            return;
        }
        contentArea.getChildren().setAll(view);
        navButtons.forEach((key, button) -> {
            button.getStyleClass().remove("active");
            if (key == item) {
                button.getStyleClass().add("active");
            }
        });
        if (item == Navigation.PLAYER && playerView != null) {
            playerView.refreshQueue();
        }
    }

    private static String cssLocation() {
        java.net.URL resource = YtDownloadApp.class.getResource("/com/ytdown/desktop/theme.css");
        return resource == null ? null : resource.toExternalForm();
    }

    @Override
    public void stop() {
        if (context != null) {
            context.close();
        }
    }
}
