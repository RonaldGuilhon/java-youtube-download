package com.ytdown.desktop;

import com.ytdown.desktop.player.PlaybackService;
import com.ytdown.desktop.ui.Icons;
import com.ytdown.desktop.ui.Navigation;
import com.ytdown.desktop.ui.component.NowPlayingBar;
import com.ytdown.desktop.ui.component.Toaster;
import com.ytdown.desktop.ui.view.DashboardView;
import com.ytdown.desktop.ui.view.DownloadView;
import com.ytdown.desktop.ui.view.LibraryView;
import com.ytdown.desktop.ui.view.PlayerView;
import com.ytdown.desktop.ui.view.PlaylistsView;
import com.ytdown.desktop.ui.view.SettingsView;
import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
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
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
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
    private LibraryView libraryView;
    private BorderPane root;
    private Region sidebar;
    private Button collapseButton;
    private final List<Label> sidebarTexts = new ArrayList<>();
    private final List<Region> sidebarExtras = new ArrayList<>();
    private boolean sidebarCollapsed;
    private boolean cinemaMode;
    private Navigation currentNavigation;

    @Override
    public void start(Stage stage) {
        context = AppContext.bootstrap();

        downloadView = new DownloadView(context);
        playerView = new PlayerView(context, this::select, this::setCinemaMode);
        libraryView = new LibraryView(context, this::select);
        views.put(Navigation.HOME, new DashboardView(context, this::select));
        views.put(Navigation.DOWNLOAD, downloadView);
        views.put(Navigation.PLAYER, playerView);
        views.put(Navigation.LIBRARY, libraryView);
        views.put(Navigation.PLAYLISTS, new PlaylistsView(context));
        views.put(Navigation.SETTINGS, new SettingsView(context));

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

        // Ao sair da tela cheia (inclusive pelo ESC do sistema), encerra o modo cinema.
        stage.fullScreenProperty().addListener((obs, was, now) -> {
            if (was && !now && cinemaMode && playerView != null) {
                playerView.setCinema(false);
            }
        });

        select(Navigation.HOME);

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
            if (event.isControlDown() && event.getCode() == KeyCode.F) {
                select(Navigation.LIBRARY);
                if (libraryView != null) {
                    libraryView.focusSearch();
                }
                event.consume();
                return;
            }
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
        Label tagline = new Label("baixe e ouca");
        tagline.getStyleClass().add("sidebar-tagline");
        VBox brand = new VBox(2, logo, tagline);
        brand.setPadding(new Insets(8, 0, 18, 8));
        sidebarTexts.add(logo);
        sidebarTexts.add(tagline);

        collapseButton = new Button();
        collapseButton.setGraphic(Icons.of(Icons.MENU, 18, "nav-icon"));
        collapseButton.getStyleClass().add("icon-button");
        collapseButton.setTooltip(new Tooltip("Recolher/expandir menu"));
        collapseButton.setOnAction(event -> setSidebarCollapsed(!sidebarCollapsed));

        Region brandSpacer = new Region();
        HBox.setHgrow(brandSpacer, Priority.ALWAYS);
        HBox brandRow = new HBox(8, brand, brandSpacer, collapseButton);
        brandRow.setAlignment(Pos.TOP_LEFT);

        VBox nav = new VBox(4);
        addNavGroup(nav, "Navegar");
        addNavButton(nav, Navigation.HOME);
        addNavButton(nav, Navigation.DOWNLOAD);
        addNavGroup(nav, "Sua midia");
        addNavButton(nav, Navigation.LIBRARY);
        addNavButton(nav, Navigation.PLAYER);
        addNavButton(nav, Navigation.PLAYLISTS);
        addNavGroup(nav, "Sistema");
        addNavButton(nav, Navigation.SETTINGS);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        VBox tools = toolStatusBox();
        sidebarExtras.add(tools);

        sidebar = new VBox(6, brandRow, nav, spacer, tools);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(230);
        sidebar.setMinWidth(210);
        sidebar.setPadding(new Insets(16, 12, 14, 12));
        return sidebar;
    }

    private void addNavGroup(VBox nav, String text) {
        Label group = new Label(text.toUpperCase());
        group.getStyleClass().add("sidebar-section");
        group.setPadding(new Insets(12, 8, 2, 8));
        sidebarTexts.add(group);
        nav.getChildren().add(group);
    }

    private void addNavButton(VBox nav, Navigation item) {
        Button button = new Button(item.label());
        button.setGraphic(Icons.of(item.icon(), 18, "nav-icon"));
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setTooltip(new Tooltip(item.label()));
        button.setOnAction(event -> select(item));
        navButtons.put(item, button);
        nav.getChildren().add(button);
    }

    private void setSidebarCollapsed(boolean collapsed) {
        sidebarCollapsed = collapsed;
        if (sidebar == null) {
            return;
        }
        sidebar.getStyleClass().remove("sidebar-collapsed");
        if (collapsed) {
            sidebar.getStyleClass().add("sidebar-collapsed");
        }
        sidebar.setPrefWidth(collapsed ? 76 : 230);
        sidebar.setMinWidth(collapsed ? 72 : 210);
        for (Label label : sidebarTexts) {
            label.setVisible(!collapsed);
            label.setManaged(!collapsed);
        }
        for (Region extra : sidebarExtras) {
            extra.setVisible(!collapsed);
            extra.setManaged(!collapsed);
        }
        navButtons.forEach((item, button) -> {
            button.setText(collapsed ? "" : item.label());
            button.setContentDisplay(collapsed ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT);
            button.setAlignment(collapsed ? Pos.CENTER : Pos.CENTER_LEFT);
        });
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
        if (sidebar != null) {
            // Mantem o no na cena e apenas alterna visibilidade: evita ficar oculto
            // apos sair do modo cinema.
            sidebar.setVisible(!enabled);
            sidebar.setManaged(!enabled);
        }
        if (root != null) {
            root.requestLayout();
        }
        if (!enabled) {
            clampWindowToScreen();
            // A saida da tela cheia no Windows e assincrona: reajusta depois que
            // o JavaFX termina de restaurar a janela.
            javafx.animation.PauseTransition delay =
                    new javafx.animation.PauseTransition(Duration.millis(260));
            delay.setOnFinished(event -> {
                clampWindowToScreen();
                if (root != null) {
                    root.requestLayout();
                }
            });
            delay.play();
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
        navButtons.forEach((key, button) -> {
            button.getStyleClass().remove("active");
            if (key == item) {
                button.getStyleClass().add("active");
            }
        });
        if (item == Navigation.PLAYER && playerView != null) {
            playerView.refreshQueue();
        }
        if (currentNavigation == item) {
            return;
        }
        currentNavigation = item;
        view.setOpacity(0);
        contentArea.getChildren().setAll(view);
        FadeTransition fade = new FadeTransition(Duration.millis(180), view);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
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
