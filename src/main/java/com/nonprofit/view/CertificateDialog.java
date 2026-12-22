package com.nonprofit.view;

import com.nonprofit.model.Certificate;
import javafx.geometry.Pos;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Paper;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Scale;
import org.kordamp.ikonli.javafx.FontIcon;

/** Shows a volunteer's certificate as a designed A4 landscape page that can be printed or saved as PDF. */
public final class CertificateDialog {

    private static final double WIDTH = 760;
    private static final double HEIGHT = 520;

    private CertificateDialog() {
    }

    public static void show(Node owner, Certificate certificate) {
        Region page = createPage(certificate);
        Label error = new Label();
        error.getStyleClass().add("error-text");
        VBox content = new VBox(8, page, error);
        content.setStyle("-fx-padding: 16;");

        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(owner.getScene().getStylesheets());
        dialog.setTitle("Certificate");
        dialog.getDialogPane().setContent(content);
        ButtonType printType = new ButtonType("Print", ButtonBar.ButtonData.LEFT);
        dialog.getDialogPane().getButtonTypes().addAll(printType, ButtonType.CLOSE);
        Button print = (Button) dialog.getDialogPane().lookupButton(printType);
        print.setGraphic(new FontIcon("mdi2p-printer"));
        print.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            e.consume(); // keep the certificate open
            error.setText(print(createPage(certificate), page));
        });
        dialog.showAndWait();
    }

    /** The certificate itself. Styled inline, so the printed copy needs no stylesheet. */
    public static Region createPage(Certificate certificate) {
        VBox page = new VBox(14,
                text("ATHAR", 26, "#B8903A", true),
                text("Certificate of Volunteering", 34, "#1B3A6B", true),
                text("This certificate is proudly presented to", 15, "#5B6573", false),
                text(certificate.getVolunteer().getName(), 32, "#12294C", true),
                text("who " + certificate.getText(), 16, "#262B33", false),
                text("Thank you for the difference you made.", 15, "#5B6573", false),
                text("Issued " + certificate.getFormattedIssueDate() + "   ·   Certificate "
                        + certificate.getCertificateId(), 13, "#5B6573", false));
        page.setAlignment(Pos.CENTER);
        page.setMinSize(WIDTH, HEIGHT);
        page.setPrefSize(WIDTH, HEIGHT);
        page.setMaxSize(WIDTH, HEIGHT);
        page.setStyle("-fx-background-color: #B8903A, white, #1B3A6B, #FDFAF1; "
                + "-fx-background-insets: 0, 6, 12, 14; -fx-padding: 40 60;");
        return page;
    }

    private static Label text(String value, int size, String color, boolean bold) {
        Label label = new Label(value);
        label.setWrapText(true);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setStyle("-fx-font-family: 'Segoe UI'; -fx-font-size: " + size + "px; -fx-text-fill: " + color + ";"
                + (bold ? " -fx-font-weight: bold;" : ""));
        return label;
    }

    /** Prints one page; returns the error to show, or an empty text. */
    private static String print(Region page, Node owner) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            return "No printer was found on this computer.";
        }
        job.getJobSettings().setPageLayout(job.getPrinter()
                .createPageLayout(Paper.A4, PageOrientation.LANDSCAPE, Printer.MarginType.DEFAULT));
        if (!job.showPrintDialog(owner.getScene().getWindow())) {
            job.cancelJob();
            return "";
        }
        PageLayout layout = job.getJobSettings().getPageLayout();
        double scale = Math.min(layout.getPrintableWidth() / WIDTH, layout.getPrintableHeight() / HEIGHT);
        page.getTransforms().add(new Scale(scale, scale));
        new javafx.scene.Scene(page); // gives the copy a layout before printing
        page.applyCss();
        page.layout();
        return job.printPage(page) && job.endJob() ? "" : "The certificate could not be printed.";
    }
}
