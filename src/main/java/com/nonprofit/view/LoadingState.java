package com.nonprofit.view;

import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;

/**
 * Spinner with a message, shown in place of a list or table while its data is loading.
 * Used in FXML, or from code as a table's placeholder.
 */
public class LoadingState extends VBox {

    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Label label = new Label();

    public LoadingState() {
        this("Loading…");
    }

    public LoadingState(String text) {
        getStyleClass().add("empty-state");
        spinner.setPrefSize(36, 36);
        label.getStyleClass().add("caption");
        label.setWrapText(true);
        label.setText(text);
        getChildren().addAll(spinner, label);
    }

    public String getText() {
        return label.getText();
    }

    public void setText(String text) {
        label.setText(text);
    }

    /** The data arrived: takes no more space. */
    public void hide() {
        setVisible(false);
        setManaged(false);
    }

    /** Loading failed: the spinner is replaced by what went wrong. */
    public void fail(String message) {
        spinner.setVisible(false);
        spinner.setManaged(false);
        label.setText(message);
    }
}
