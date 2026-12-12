package com.ytdown.desktop.player;

import com.ytdown.domain.model.MediaTrack;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Controla a reproducao de midia dentro do aplicativo.
 * <p>Mantem uma fila (a biblioteca ou uma playlist), oferece modo aleatorio,
 * repeticao de faixa/lista, avanco automatico e controle de volume.
 */
public final class PlaybackService {

    private static final Logger log = LoggerFactory.getLogger(PlaybackService.class);

    /** Modos de repeticao disponiveis. */
    public enum RepeatMode {
        OFF("Repeticao desligada"),
        ALL("Repetir fila"),
        ONE("Repetir faixa");

        private final String label;

        RepeatMode(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public RepeatMode next() {
            if (this == OFF) return ALL;
            if (this == ALL) return ONE;
            return OFF;
        }
    }

    private final List<MediaTrack> queue = new ArrayList<>();
    private final Deque<Integer> shuffleBag = new ArrayDeque<>();
    private final ObjectProperty<MediaTrack> currentTrack = new SimpleObjectProperty<>();
    private final ReadOnlyBooleanWrapper playing = new ReadOnlyBooleanWrapper(false);
    private final DoubleProperty progress = new SimpleDoubleProperty(0);
    private final ObjectProperty<Duration> currentTime = new SimpleObjectProperty<>(Duration.ZERO);
    private final ObjectProperty<Duration> totalTime = new SimpleObjectProperty<>(Duration.ZERO);
    private final DoubleProperty volume = new SimpleDoubleProperty(0.8);
    private final BooleanProperty muted = new SimpleBooleanProperty(false);
    private final BooleanProperty shuffle = new SimpleBooleanProperty(false);
    private final ObjectProperty<RepeatMode> repeatMode = new SimpleObjectProperty<>(RepeatMode.OFF);
    private final ReadOnlyObjectWrapper<String> lastError = new ReadOnlyObjectWrapper<>("");

    private MediaPlayer player;
    private int cursor = -1;
    private String queueLabel = "Biblioteca";

    // --------------------------------------------------------------- estado ----

    public ReadOnlyObjectProperty<MediaTrack> currentTrackProperty() {
        return currentTrack;
    }

    public ReadOnlyBooleanProperty playingProperty() {
        return playing.getReadOnlyProperty();
    }

    public DoubleProperty progressProperty() {
        return progress;
    }

    public ObjectProperty<Duration> currentTimeProperty() {
        return currentTime;
    }

    public ObjectProperty<Duration> totalTimeProperty() {
        return totalTime;
    }

    public DoubleProperty volumeProperty() {
        return volume;
    }

    public BooleanProperty mutedProperty() {
        return muted;
    }

    public BooleanProperty shuffleProperty() {
        return shuffle;
    }

    public ObjectProperty<RepeatMode> repeatModeProperty() {
        return repeatMode;
    }

    public ReadOnlyObjectProperty<String> lastErrorProperty() {
        return lastError.getReadOnlyProperty();
    }

    public List<MediaTrack> queue() {
        return Collections.unmodifiableList(new ArrayList<MediaTrack>(queue));
    }

    public String queueLabel() {
        return queueLabel;
    }

    public int currentIndex() {
        return cursor;
    }

    // ---------------------------------------------------------------- fila ----

    /** Define a fila de reproducao e inicia (ou nao) o item informado. */
    public void setQueue(List<MediaTrack> tracks, int startIndex, String label) {
        queue.clear();
        if (tracks != null) {
            queue.addAll(tracks);
        }
        queueLabel = label == null ? "Fila" : label;
        shuffleBag.clear();
        if (queue.isEmpty()) {
            stop();
            return;
        }
        int index = Math.max(0, Math.min(startIndex, queue.size() - 1));
        if (shuffle.get()) {
            refillShuffleBag(index);
        }
        playIndex(index);
    }

    public void enqueue(List<MediaTrack> tracks, String label) {
        boolean wasEmpty = queue.isEmpty();
        queue.addAll(tracks);
        queueLabel = label == null ? queueLabel : label;
        shuffleBag.clear();
        if (wasEmpty && !queue.isEmpty()) {
            playIndex(0);
        }
    }

    /** Toca uma faixa especifica; se ela nao estiver na fila, adiciona ao final. */
    public void playTrack(MediaTrack track) {
        if (track == null) {
            return;
        }
        int index = indexOf(track);
        if (index < 0) {
            queue.add(track);
            index = queue.size() - 1;
        }
        if (shuffle.get()) {
            refillShuffleBag(index);
        }
        playIndex(index);
    }

    private int indexOf(MediaTrack track) {
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).filePath().equals(track.filePath())) {
                return i;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------- reprodução ----

    public void playIndex(int index) {
        if (index < 0 || index >= queue.size()) {
            return;
        }
        MediaTrack track = queue.get(index);
        disposePlayer();
        try {
            Media media = new Media(track.filePath().toUri().toString());
            MediaPlayer created = new MediaPlayer(media);
            created.setVolume(muted.get() ? 0 : volume.get());
            created.setOnReady(() -> {
                totalTime.set(created.getTotalDuration());
                created.play();
            });
            created.currentTimeProperty().addListener((obs, old, now) -> {
                currentTime.set(now);
                Duration total = created.getTotalDuration();
                if (total != null && total.greaterThan(Duration.ZERO)) {
                    progress.set(now.toMillis() / total.toMillis());
                }
            });
            created.setOnPlaying(() -> playing.set(true));
            created.setOnPaused(() -> playing.set(false));
            created.setOnStopped(() -> playing.set(false));
            created.setOnEndOfMedia(this::onTrackFinished);
            created.setOnError(() -> {
                String message = created.getError() == null ? "" : created.getError().getMessage();
                lastError.set("Nao foi possivel reproduzir " + track.title() + ": " + message);
                log.warn("Erro de reproducao em {}: {}", track.filePath(), message);
                playing.set(false);
            });

            this.player = created;
            this.cursor = index;
            currentTrack.set(track);
            progress.set(0);
            currentTime.set(Duration.ZERO);
            totalTime.set(Duration.ZERO);
        } catch (RuntimeException ex) {
            lastError.set("Arquivo de midia invalido: " + track.filePath());
            log.warn("Falha ao abrir a midia {}: {}", track.filePath(), ex.getMessage());
        }
    }

    private void onTrackFinished() {
        if (repeatMode.get() == RepeatMode.ONE) {
            if (player != null) {
                player.seek(Duration.ZERO);
                player.play();
            }
            return;
        }
        boolean atEnd = !shuffle.get() && cursor >= queue.size() - 1;
        if (atEnd && repeatMode.get() == RepeatMode.OFF) {
            playing.set(false);
            progress.set(0);
            if (player != null) {
                player.seek(Duration.ZERO);
            }
            return;
        }
        next(true);
    }

    public void togglePlayPause() {
        if (player == null) {
            if (!queue.isEmpty()) {
                playIndex(cursor < 0 ? 0 : cursor);
            }
            return;
        }
        if (player.getStatus() == MediaPlayer.Status.PLAYING) {
            player.pause();
        } else {
            player.play();
        }
    }

    public void next(boolean automatic) {
        if (queue.isEmpty()) {
            return;
        }
        if (shuffle.get()) {
            if (shuffleBag.isEmpty()) {
                if (automatic && repeatMode.get() == RepeatMode.OFF) {
                    playing.set(false);
                    progress.set(0);
                    if (player != null) {
                        player.seek(Duration.ZERO);
                    }
                    return;
                }
                refillShuffleBag(cursor);
                if (shuffleBag.isEmpty()) {
                    return;
                }
            }
            Integer nextIndex = shuffleBag.poll();
            if (nextIndex != null) {
                playIndex(nextIndex);
            }
            return;
        }
        int nextIndex = cursor + 1;
        if (nextIndex >= queue.size()) {
            if (automatic && repeatMode.get() == RepeatMode.OFF) {
                playing.set(false);
                return;
            }
            nextIndex = 0;
        }
        playIndex(nextIndex);
    }

    public void next() {
        next(false);
    }

    /** Volta para o inicio da faixa atual ou para a faixa anterior. */
    public void previous() {
        if (player != null && player.getCurrentTime() != null
                && player.getCurrentTime().greaterThan(Duration.seconds(3))) {
            player.seek(Duration.ZERO);
            return;
        }
        if (queue.isEmpty()) {
            return;
        }
        int previousIndex = cursor - 1;
        if (previousIndex < 0) {
            previousIndex = queue.size() - 1;
        }
        playIndex(previousIndex);
    }

    public void seekTo(double fraction) {
        if (player == null || player.getTotalDuration() == null) {
            return;
        }
        double clamped = Math.max(0, Math.min(fraction, 1));
        player.seek(player.getTotalDuration().multiply(clamped));
    }

    public void setVolume(double value) {
        double clamped = Math.max(0, Math.min(value, 1));
        volume.set(clamped);
        if (clamped > 0) {
            muted.set(false);
        }
        applyVolume();
    }

    /** Ativa/desativa o mudo preservando o volume configurado. */
    public void setMuted(boolean value) {
        muted.set(value);
        applyVolume();
    }

    public void toggleMute() {
        setMuted(!muted.get());
    }

    private void applyVolume() {
        if (player != null) {
            player.setVolume(muted.get() ? 0 : volume.get());
        }
    }

    /** Avanca/retrocede a faixa atual em alguns segundos. */
    public void skip(double seconds) {
        if (player == null || player.getCurrentTime() == null) {
            return;
        }
        Duration total = player.getTotalDuration();
        if (total == null || total.equals(Duration.ZERO)) {
            return;
        }
        Duration target = player.getCurrentTime().add(Duration.seconds(seconds));
        if (target.lessThan(Duration.ZERO)) {
            target = Duration.ZERO;
        } else if (target.greaterThan(total)) {
            target = total;
        }
        player.seek(target);
    }

    public void setShuffle(boolean enabled) {
        shuffle.set(enabled);
        shuffleBag.clear();
        if (enabled) {
            refillShuffleBag(cursor);
        }
    }

    public void toggleShuffle() {
        setShuffle(!shuffle.get());
    }

    public void cycleRepeat() {
        repeatMode.set(repeatMode.get().next());
    }

    private void refillShuffleBag(int currentIndex) {
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < queue.size(); i++) {
            if (i != currentIndex) {
                indexes.add(i);
            }
        }
        Collections.shuffle(indexes);
        shuffleBag.clear();
        shuffleBag.addAll(indexes);
    }

    public void stop() {
        if (player != null) {
            player.stop();
        }
        playing.set(false);
        progress.set(0);
    }

    public void dispose() {
        disposePlayer();
        currentTrack.set(null);
        queue.clear();
        playing.set(false);
    }

    private void disposePlayer() {
        if (player != null) {
            try {
                player.stop();
                player.dispose();
            } catch (RuntimeException ex) {
                log.debug("Falha ao liberar o player: {}", ex.getMessage());
            }
            player = null;
        }
    }
}
