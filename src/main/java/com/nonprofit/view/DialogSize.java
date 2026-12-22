package com.nonprofit.view;

import javafx.application.Platform;
import javafx.beans.value.ObservableValue;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.layout.Region;

/** JavaFX sizes a dialog once, so fields or messages that appear later push its buttons out of view. */
public final class DialogSize {

    private DialogSize() {
    }

    /** Fits the dialog to its content, now and whenever one of the values changes. */
    public static void fit(Dialog<?> dialog, ObservableValue<?>... changes) {
        for (ObservableValue<?> change : changes) {
            // Later: the controls have to take the new value before they can be measured
            change.addListener((obs, was, is) -> Platform.runLater(() -> resize(dialog.getDialogPane())));
        }
        resize(dialog.getDialogPane());
    }

    private static void resize(DialogPane pane) {
        Region content = (Region) pane.getContent();
        pane.applyCss();
        // Wrapped text is only measured correctly for a known width
        double width = content.getWidth() > 0 ? content.getWidth() : content.prefWidth(-1);
        content.setPrefHeight(Region.USE_COMPUTED_SIZE);
        content.setPrefHeight(content.prefHeight(width));
        pane.getScene().getWindow().sizeToScene();
    }
}
