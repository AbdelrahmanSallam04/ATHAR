package com.nonprofit.controller;

import com.nonprofit.pattern.proxy.AccessDeniedException;
import javafx.concurrent.Task;
import javafx.scene.Node;
import javafx.scene.control.Button;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Runs database work off the UI thread; both callbacks run back on the UI thread. */
final class Background {

    private Background() {
    }

    /** onError gets the message to show: the rule that was broken, or fallbackError for technical errors. */
    static <T> void run(Callable<T> work, Consumer<T> onSuccess, String fallbackError, Consumer<String> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> {
            Throwable error = task.getException();
            // Exact types only: Hibernate errors can be subclasses of these
            boolean brokenRule = error.getClass() == IllegalArgumentException.class
                    || error.getClass() == IllegalStateException.class
                    || error instanceof AccessDeniedException;
            if (!brokenRule) {
                error.printStackTrace();
            }
            onError.accept(brokenRule ? error.getMessage() : fallbackError);
        });
        Thread worker = new Thread(task, "background-worker");
        worker.setDaemon(true);
        worker.start();
    }

    /** Like run, for saving a change: the area is locked until it is done, and the button says so. */
    static <T> void save(Node area, Button button, Callable<T> work, Consumer<T> onSuccess,
                         String fallbackError, Consumer<String> onError) {
        String text = button.getText();
        button.setText("Saving…");
        area.setDisable(true);
        Runnable unlock = () -> {
            area.setDisable(false);
            button.setText(text);
        };
        run(work, result -> {
            unlock.run();
            onSuccess.accept(result);
        }, fallbackError, message -> {
            unlock.run();
            onError.accept(message);
        });
    }
}
