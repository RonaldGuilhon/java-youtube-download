package com.ytdown.desktop.util;

import javafx.concurrent.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Executa trabalho bloqueante em thread de fundo e devolve na thread da interface. */
public final class Background {

    private static final Logger log = LoggerFactory.getLogger(Background.class);

    private Background() {
    }

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onFailure) {
        Task<T> task = new Task<T>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> {
            Throwable error = task.getException() == null
                    ? new IllegalStateException("Falha inesperada") : task.getException();
            log.warn("Tarefa de fundo falhou: {}", error.getMessage());
            onFailure.accept(error);
        });

        Thread thread = new Thread(task, "ytdown-worker");
        thread.setDaemon(true);
        thread.start();
    }

    public static <T> Task<T> task(Callable<T> work) {
        return new Task<T>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
    }
}
