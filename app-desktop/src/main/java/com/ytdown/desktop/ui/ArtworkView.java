package com.ytdown.desktop.ui;

import com.ytdown.desktop.ui.Icons;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Capa (album art) com placeholder. Carrega a imagem de forma assincrona e
 * aplica cantos arredondados.
 */
public final class ArtworkView extends StackPane {

    private final ImageView imageView = new ImageView();
    private final StackPane placeholder = new StackPane();
    private double size;

    public ArtworkView(double size, double arc) {
        this.size = size;
        getStyleClass().add("artwork");
        setMinSize(size, size);
        setPrefSize(size, size);
        setMaxSize(size, size);

        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);

        placeholder.getStyleClass().add("artwork-placeholder");
        placeholder.setAlignment(Pos.CENTER);
        placeholder.getChildren().add(Icons.of(Icons.MUSIC, size * 0.4, "artwork-icon"));

        Rectangle clip = new Rectangle(size, size);
        clip.setArcWidth(arc);
        clip.setArcHeight(arc);
        setClip(clip);

        getChildren().addAll(placeholder, imageView);
        showPlaceholder();
    }

    /** Redimensiona a capa (usado quando a view muda de tamanho fixo). */
    public void setSize(double newSize) {
        this.size = newSize;
        setMinSize(newSize, newSize);
        setPrefSize(newSize, newSize);
        setMaxSize(newSize, newSize);
        Rectangle clip = new Rectangle(newSize, newSize);
        clip.setArcWidth(newSize * 0.06);
        clip.setArcHeight(newSize * 0.06);
        setClip(clip);
        imageView.setFitWidth(newSize);
        imageView.setFitHeight(newSize);
    }

    public void setArtwork(Path file) {
        if (file == null || !Files.isRegularFile(file)) {
            showPlaceholder();
            return;
        }
        try {
            Image image = new Image(new File(file.toString()).toURI().toString(),
                    size, size, true, true, true);
            if (image.isError()) {
                showPlaceholder();
                return;
            }
            imageView.setImage(image);
            imageView.setFitWidth(size);
            imageView.setFitHeight(size);
            imageView.setVisible(true);
            placeholder.setVisible(false);
        } catch (RuntimeException ex) {
            showPlaceholder();
        }
    }

    private void showPlaceholder() {
        imageView.setImage(null);
        imageView.setVisible(false);
        placeholder.setVisible(true);
    }
}
