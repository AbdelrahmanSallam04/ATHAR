package com.nonprofit.view;

import com.nonprofit.model.Receipt;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

/**
 * The one receipt dialog shown after any donation (money or in-kind),
 * so every receipt has the same layout and wording.
 */
public final class ReceiptDialog {

    private ReceiptDialog() {
    }

    /**
     * @param owner       any node in the calling window (used for owner and stylesheets)
     * @param receipt     the receipt to show
     * @param subtitle    line under the title, e.g. "Your donation has been received."
     * @param methodLabel row label for the method, e.g. "Payment method" or "Fulfillment method"
     */
    public static void show(Node owner, Receipt receipt, String subtitle, String methodLabel) {
        FontIcon icon = new FontIcon("mdi2c-check-circle");
        icon.setIconSize(48);
        icon.getStyleClass().add("success-icon");

        Label title = new Label("Thank you, " + receipt.getUserName() + "!");
        title.getStyleClass().add("h3");
        Label caption = new Label(subtitle);
        caption.getStyleClass().add("caption");
        caption.setWrapText(true);

        GridPane rows = new GridPane();
        rows.setHgap(24);
        rows.setVgap(10);
        ColumnConstraints keyColumn = new ColumnConstraints();
        keyColumn.setMinWidth(130);
        ColumnConstraints valueColumn = new ColumnConstraints();
        valueColumn.setFillWidth(true);
        rows.getColumnConstraints().addAll(keyColumn, valueColumn);

        int row = 0;
        addRow(rows, row++, "Receipt No.", receipt.getReceiptId());
        if (receipt.getAmount() > 0) {
            addRow(rows, row++, "Amount", String.format("EGP %,.2f", receipt.getAmount()));
        }
        addRow(rows, row++, methodLabel, receipt.getPaymentMethod());
        addRow(rows, row++, "Donation", receipt.getDescription());
        if (!receipt.getDetails().isEmpty()) {
            addRow(rows, row++, "Instructions", receipt.getDetails());
        }
        addRow(rows, row, "Date", receipt.getFormattedDate());

        VBox content = new VBox(12, icon, title, caption, rows);
        content.setStyle("-fx-padding: 16 24 8 24; -fx-pref-width: 520px;");

        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner.getScene().getWindow());
        dialog.setTitle("Donation Receipt");
        dialog.getDialogPane().getStylesheets().addAll(owner.getScene().getStylesheets());
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Done", ButtonBar.ButtonData.OK_DONE));
        dialog.showAndWait();
    }

    private static void addRow(GridPane grid, int row, String key, String value) {
        Label keyLabel = new Label(key);
        keyLabel.getStyleClass().add("summary-key");
        Label valueLabel = new Label(value);
        valueLabel.getStyleClass().add("summary-value");
        valueLabel.setWrapText(true);
        grid.addRow(row, keyLabel, valueLabel);
    }
}
