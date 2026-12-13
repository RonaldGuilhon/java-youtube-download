package com.ytdown.desktop;

import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.Navigation;
import com.ytdown.desktop.ui.component.NowPlayingBar;
import com.ytdown.desktop.ui.component.Toaster;
import com.ytdown.desktop.ui.view.DownloadView;
import com.ytdown.desktop.ui.view.LibraryView;
import com.ytdown.desktop.ui.view.PlayerView;
import com.ytdown.desktop.ui.view.PlaylistsView;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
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
    private BorderPane root;
    private Region sidebar;
    private boolean cinemaMode;

    @Override
    public void start(Stage stage) {
        context = AppContext.bootstrap();

        downloadView = new DownloadView(context);
        playerView = new PlayerView(context, this::select, this::setCinemaMode);
        views.put(Navigation.DOWNLOAD, downloadView);
        views.put(Navigation.PLAYER, playerView);
        views.put(Navigation.LIBRARY, new LibraryView(context, this::select));
        views.put(Navigation.PLAYLISTS, new PlaylistsView(context));

        contentArea.getStyleClass().add("content-area");

        root = new BorderPane();
        root.getStyleClass().add("app-shell");
        sidebar = buildSidebar();
        root.setLeft(sidebar);
        root.setCenter(contentArea);
        root.setBottom(new NowPlayingBar(context.player(), () -> select(Navigation.PLAYER)));

        StackPane shell = new StackPane(root, Toaster.createLayer());

        Scene scene = new Scene(shell, 1200, 780);
        String css = cssLocation();
        if (css != null) {
            scene.getStylesheets().add(css);
        }
        installShortcuts(scene);
        installDragAndDrop(scene);
        context.player().lastErrorProperty().addListener((obs, old, now) -> {
            if (now != null && !now.trim().isEmpty()) {
                Toaster.error(now);
            }
        });
        context.player().lastNoticeProperty().addListener((obs, old, now) -> {
            if (now != null && !now.trim().isEmpty()) {
                Toaster.info(now);
            }
        });

        stage.setTitle("YouTube Downloader");
        stage.setMinWidth(1000);
        stage.setMinHeight(660);
        stage.setScene(scene);
        stage.show();

        select(Navigation.DOWNLOAD);

        // Ao iniciar qualquer video/musica, leva o usuario direto para o player.
        context.player().currentTrackProperty().addListener((obs, old, now) -> {
            if (now != null) {
                select(Navigation.PLAYER);
            }
        });

        if (!context.toolsReady()) {
            downloadView.warn("yt-dlp nao encontrado. Execute scripts\\bootstrap.ps1 para instalar as ferramentas.");
        } else {
            Toaster.info("Cole ou arraste um link do YouTube para comecar.");
        }
        log.info("Janela iniciada. {}", context.infrastructure().tools().diagnostic());
    }

    // ------------------------------------------------------------- atalhos ----

    private void installShortcuts(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE && cinemaMode) {
                playerView.setCinema(false);
                event.consume();
                return;
            }
            if (event.isControlDown()) {
                if (event.getCode() == KeyCode.ENTER) {
                    select(Navigation.DOWNLOAD);
                    downloadView.startDownload();
                    event.consume();
                    return;
                }
                if (event.getCode().isDigitKey()) {
                    Navigation target = navigationAt(event.getCode().getName());
                    if (target != null) {
                        select(target);
                        event.consume();
                    }
                    return;
                }
            }
            if (isEditableFocus(scene.getFocusOwner())) {
                return;
            }
            PlaybackService player = context.player();
            switch (event.getCode()) {
                case SPACE:
                    player.togglePlayPause();
                    event.consume();
                    break;
                case LEFT:
                    player.skip(-5);
                    event.consume();
                    break;
                case RIGHT:
                    player.skip(5);
                    event.consume();
                    break;
                case UP:
                    player.setVolume(player.volumeProperty().get() + 0.05);
                    event.consume();
                    break;
                case DOWN:
                    player.setVolume(player.volumeProperty().get() - 0.05);
                    event.consume();
                    break;
                default:
                    break;
            }
        });
    }

    private Navigation navigationAt(String digit) {
        int value;
        try {
            value = Integer.parseInt(digit);
        } catch (NumberFormatException ex) {
            return null;
        }
        Navigation[] items = Navigation.values();
        int index = value - 1;
        return index >= 0 && index < items.length ? items[index] : null;
    }

    /** Evita capturar teclas quando o foco esta em um campo que as utiliza. */
    private static boolean isEditableFocus(Node node) {
        return node instanceof TextInputControl
                || node instanceof Slider
                || node instanceof ComboBoxBase;
    }

    // --------------------------------------------------------- arrastar-soltar ----

    private void installDragAndDrop(Scene scene) {
        scene.setOnDragOver(event -> {
            if (looksLikeLink(event.getDragboard())) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        scene.setOnDragDropped(event -> {
            String url = extractLink(event.getDragboard());
            boolean success = false;
            if (url != null) {
                select(Navigation.DOWNLOAD);
                downloadView.setUrlAndAnalyze(url);
                success = true;
            }
            event.setDropCompleted(success);
            event.consume();
        });
    }

    private static boolean looksLikeLink(Dragboard board) {
        return board.hasUrl() || (board.hasString() && board.getString() != null
                && board.getString().startsWith("http"));
    }

    private static String extractLink(Dragboard board) {
        String url = board.hasUrl() ? board.getUrl() : board.getString();
        if (url == null) {
            return null;
        }
        url = url.trim();
        return url.startsWith("http") ? url : null;
    }

    // ------------------------------------------------------------- navegacao ----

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

    /** Modo cinema: esconde o menu lateral para dar mais espaco ao player. */
    public void setCinemaMode(boolean enabled) {
        cinemaMode = enabled;
        if (root != null) {
            root.setLeft(enabled ? null : sidebar);
            root.requestLayout();
        }
        if (!enabled) {
            clampWindowToScreen();
        }
    }

    /** Garante que a janela nao ultrapasse a area visivel da tela. */
    private void clampWindowToScreen() {
        if (root == null || root.getScene() == null || !(root.getScene().getWindow() instanceof Stage)) {
            return;
        }
        Stage stage = (Stage) root.getScene().getWindow();
        if (stage.isFullScreen()) {
            return;
        }
        javafx.stage.Screen screen = javafx.stage.Screen
                .getScreensForRectangle(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight())
                .stream().findFirst().orElse(javafx.stage.Screen.getPrimary());
        javafx.geometry.Rectangle2D screenArea = screen.getVisualBounds();
        double width = Math.min(stage.getWidth(), screenArea.getWidth());
        double height = Math.min(stage.getHeight(), screenArea.getHeight());
        double x = Math.max(screenArea.getMinX(), Math.min(stage.getX(), screenArea.getMaxX() - width));
        double y = Math.max(screenArea.getMinY(), Math.min(stage.getY(), screenArea.getMaxY() - height));
        if (width != stage.getWidth() || height != stage.getHeight()
                || x != stage.getX() || y != stage.getY()) {
            stage.setX(x);
            stage.setY(y);
            stage.setWidth(width);
            stage.setHeight(height);
        }
    }

    private void select(Navigation item) {
        Region view = views.get(item);
        if (view == null) {
            return;
        }
        if (cinemaMode && item != Navigation.PLAYER && playerView != null) {
            playerView.setCinema(false);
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
