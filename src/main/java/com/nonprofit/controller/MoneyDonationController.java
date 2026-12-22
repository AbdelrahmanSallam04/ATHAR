package com.nonprofit.controller;

import com.nonprofit.pattern.factory.payment.CashPaymentCreator;
import com.nonprofit.pattern.factory.payment.CheckPaymentCreator;
import com.nonprofit.pattern.factory.payment.FawryPaymentCreator;
import com.nonprofit.pattern.factory.payment.InstaPayPaymentCreator;
import com.nonprofit.pattern.factory.payment.OnlinePaymentCreator;
import com.nonprofit.pattern.factory.payment.PaymentCreator;
import com.nonprofit.pattern.factory.payment.PaymentException;
import com.nonprofit.model.Donor;
import com.nonprofit.model.Fundraiser;
import com.nonprofit.model.Receipt;
import com.nonprofit.service.DonationService;
import com.nonprofit.service.EventService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.ReceiptDialog;
import com.nonprofit.view.Toast;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Controller for money-donation.fxml.
 * Acts as the "Application" of the Factory Method pattern: it is the only
 * place that picks a concrete PaymentCreator, based on the user's choice.
 * Donor identity comes from {@link UserSession} (set at login) rather than
 * from manual text-field input.
 */
public class MoneyDonationController {

    @FXML private Label sessionDonorLabel;

    @FXML private TextField amountField;
    @FXML private Label amountError;

    @FXML private ComboBox<FundraiserOption> fundraiserCombo;
    @FXML private Label fundraiserInfo;

    @FXML private ToggleGroup paymentMethodGroup;
    @FXML private ToggleButton cashOption;
    @FXML private ToggleButton checkOption;
    @FXML private ToggleButton onlineOption;
    @FXML private ToggleButton instaPayOption;
    @FXML private ToggleButton fawryOption;
    @FXML private Label methodError;

    @FXML private GridPane checkDetailsBox;
    @FXML private TextField checkNumberField;
    @FXML private TextField bankNameField;

    @FXML private VBox onlineDetailsBox;
    @FXML private TextField cardHolderField;
    @FXML private TextField cardNumberField;
    @FXML private TextField expiryField;
    @FXML private PasswordField cvvField;

    @FXML private VBox instaPayDetailsBox;
    @FXML private TextField instaPayAddressField;

    @FXML private VBox fawryDetailsBox;
    @FXML private TextField fawryMobileField;

    @FXML private Label fundraisersLoading;

    @FXML private Label paymentErrorBanner;

    @FXML private Label summaryDonor;
    @FXML private Label summaryTarget;
    @FXML private Label summaryMethod;
    @FXML private Label summaryTotal;
    @FXML private Button donateButton;

    private final DonationService donationService = new DonationService();
    private final EventService eventService = new EventService();

    /** One choice in the "Donate to" list: a published fundraiser, or null for a general donation. */
    private record FundraiserOption(Fundraiser fundraiser) {
        static final FundraiserOption GENERAL = new FundraiserOption(null);

        @Override
        public String toString() {
            if (fundraiser == null) {
                return "General donation";
            }
            return String.format("%s  ·  EGP %,.0f of %,.0f raised", fundraiser.getName(),
                    fundraiser.getAmountRaised(), fundraiser.getTargetAmount());
        }
    }

    /** The authenticated donor for this session. */
    private Donor sessionDonor;

    @FXML
    private void initialize() {
        // Resolve the logged-in donor
        sessionDonor = UserSession.getCurrentDonor();
        String displayName = sessionDonor != null ? sessionDonor.getName() : "Guest";
        if (sessionDonorLabel != null) {
            sessionDonorLabel.setText("Donating as: " + displayName);
        }
        summaryDonor.setText(displayName);

        // Show only the fields of the selected payment method
        showWhen(checkDetailsBox, checkOption.selectedProperty().get());
        showWhen(onlineDetailsBox, onlineOption.selectedProperty().get());
        checkOption.selectedProperty().addListener((obs, was, is) -> showWhen(checkDetailsBox, is));
        onlineOption.selectedProperty().addListener((obs, was, is) -> showWhen(onlineDetailsBox, is));
        showWhen(instaPayDetailsBox, instaPayOption.isSelected());
        showWhen(fawryDetailsBox, fawryOption.isSelected());
        instaPayOption.selectedProperty().addListener((obs, was, is) -> showWhen(instaPayDetailsBox, is));
        fawryOption.selectedProperty().addListener((obs, was, is) -> showWhen(fawryDetailsBox, is));

        // "Donate to": general donation by default, published fundraisers load in the background
        fundraiserCombo.getItems().setAll(FundraiserOption.GENERAL);
        fundraiserCombo.getSelectionModel().select(FundraiserOption.GENERAL);
        fundraiserCombo.valueProperty().addListener((obs, was, is) -> updateTarget());
        updateTarget();
        loadFundraisers();

        // Messages take no space while empty
        for (Label label : new Label[]{amountError, methodError, paymentErrorBanner}) {
            label.managedProperty().bind(label.textProperty().isNotEmpty());
            label.visibleProperty().bind(label.managedProperty());
        }

        // Live summary
        amountField.textProperty().addListener((obs, was, is) -> updateTotal());
        paymentMethodGroup.selectedToggleProperty().addListener((obs, was, is) -> {
            summaryMethod.setText(is == null ? "Not selected" : ((ToggleButton) is).getText());
            if (is != null) {
                methodError.setText("");
            }
        });

        // Validate when leaving the amount field
        amountField.focusedProperty().addListener((obs, was, is) -> {
            if (!is && !amountField.getText().isBlank()) validateAmount();
        });
    }

    @FXML
    private void onQuickAmount(ActionEvent event) {
        amountField.setText((String) ((Node) event.getSource()).getUserData());
        validateAmount();
    }

    @FXML
    private void onDonate() {
        paymentErrorBanner.setText("");

        boolean valid = validateAmount() & validateMethod();
        if (!valid) {
            return;
        }

        // Use the session donor's name and contact info
        String donorName = sessionDonor != null ? sessionDonor.getName() : "Guest";
        String contact   = sessionDonor != null ? sessionDonor.getContactInfo() : "";
        double amount    = Double.parseDouble(amountField.getText().trim());
        PaymentCreator creator = createPaymentCreator();
        FundraiserOption target = fundraiserCombo.getValue();
        Fundraiser fundraiser = target != null ? target.fundraiser() : null;

        Task<Receipt> task = new Task<>() {
            @Override
            protected Receipt call() {
                return donationService.makeMoneyDonation(donorName, contact, amount, creator, fundraiser);
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false);
            Receipt receipt = task.getValue();
            receipt.printReceipt();
            Toast.success(donateButton, "Donation saved. Thank you, " + donorName + "!");
            ReceiptDialog.show(donateButton, receipt, "Your donation has been received.", "Payment method");
            clearForm();
            loadFundraisers(); // show the new amounts raised
        });
        task.setOnFailed(e -> {
            setBusy(false);
            Throwable error = task.getException();
            if (error instanceof PaymentException) {
                paymentErrorBanner.setText("Payment failed: " + error.getMessage());
            } else if (error instanceof IllegalStateException) {
                // e.g. the fundraiser was closed meanwhile
                paymentErrorBanner.setText(error.getMessage());
                loadFundraisers();
            } else {
                error.printStackTrace();
                paymentErrorBanner.setText("The donation could not be saved. " + error.getMessage());
                Toast.error(donateButton, "Something went wrong. Please try again.");
            }
        });

        setBusy(true);
        Thread worker = new Thread(task, "donation-worker");
        worker.setDaemon(true);
        worker.start();
    }

    // ---------- Fundraisers ----------

    /** Loads the published fundraisers (off the UI thread) and keeps the current choice if it is still open. */
    private void loadFundraisers() {
        showWhen(fundraisersLoading, true);
        Task<List<Fundraiser>> task = new Task<>() {
            @Override
            protected List<Fundraiser> call() {
                return eventService.getOpenFundraisers();
            }
        };
        task.setOnSucceeded(e -> {
            showWhen(fundraisersLoading, false);
            FundraiserOption current = fundraiserCombo.getValue();
            Long currentId = current != null && current.fundraiser() != null ? current.fundraiser().getEventId() : null;

            fundraiserCombo.getItems().setAll(FundraiserOption.GENERAL);
            FundraiserOption keep = FundraiserOption.GENERAL;
            for (Fundraiser f : task.getValue()) {
                FundraiserOption option = new FundraiserOption(f);
                fundraiserCombo.getItems().add(option);
                if (f.getEventId().equals(currentId)) {
                    keep = option;
                }
            }
            fundraiserCombo.getSelectionModel().select(keep);
        });
        task.setOnFailed(e -> {
            // Donating still works as a general donation
            showWhen(fundraisersLoading, false);
            task.getException().printStackTrace();
            fundraiserInfo.setText("Fundraisers could not be loaded; your donation will go to the organization fund.");
        });
        Thread worker = new Thread(task, "fundraiser-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void updateTarget() {
        FundraiserOption option = fundraiserCombo.getValue();
        if (option == null || option.fundraiser() == null) {
            summaryTarget.setText("General donation");
            fundraiserInfo.setText("Goes to the organization fund and is used wherever it is needed most.");
        } else {
            summaryTarget.setText(option.fundraiser().getName());
            fundraiserInfo.setText("Counts towards this fundraiser's target and goes into the organization fund.");
        }
    }

    /** Picks the concrete creator for the selected payment method. */
    private PaymentCreator createPaymentCreator() {
        Toggle selected = paymentMethodGroup.getSelectedToggle();
        if (selected == cashOption) {
            return new CashPaymentCreator();
        } else if (selected == checkOption) {
            return new CheckPaymentCreator(checkNumberField.getText(), bankNameField.getText());
        } else if (selected == onlineOption) {
            return new OnlinePaymentCreator(cardHolderField.getText(), cardNumberField.getText(),
                    expiryField.getText(), cvvField.getText());
        } else if (selected == instaPayOption) {
            return new InstaPayPaymentCreator(instaPayAddressField.getText());
        } else if (selected == fawryOption) {
            return new FawryPaymentCreator(fawryMobileField.getText());
        }
        return null;
    }

    // ---------- Validation ----------

    private boolean validateAmount() {
        String error = "";
        try {
            double amount = Double.parseDouble(amountField.getText().trim());
            if (amount <= 0) {
                error = "Amount must be greater than 0.";
            }
        } catch (NumberFormatException e) {
            error = "Enter the amount as a number, e.g. 500.";
        }
        markField(amountField, amountError, error);
        return error.isEmpty();
    }

    private boolean validateMethod() {
        boolean ok = paymentMethodGroup.getSelectedToggle() != null;
        methodError.setText(ok ? "" : "Choose a payment method.");
        return ok;
    }

    private void markField(Control field, Label errorLabel, String message) {
        errorLabel.setText(message);
        field.getStyleClass().remove("invalid");
        if (!message.isEmpty()) {
            field.getStyleClass().add("invalid");
        }
    }

    // ---------- UI helpers ----------

    private void updateTotal() {
        double amount = 0;
        try {
            amount = Math.max(0, Double.parseDouble(amountField.getText().trim()));
        } catch (NumberFormatException ignored) {
        }
        summaryTotal.setText(String.format("EGP %,.2f", amount));
    }

    private void setBusy(boolean busy) {
        donateButton.setDisable(busy);
        donateButton.setText(busy ? "Processing…" : "Donate now");
    }

    private static void showWhen(Node node, boolean show) {
        node.setVisible(show);
        node.setManaged(show);
    }

    private void clearForm() {
        for (TextField field : new TextField[]{amountField,
                checkNumberField, bankNameField, cardHolderField, cardNumberField, expiryField,
                instaPayAddressField, fawryMobileField}) {
            field.clear();
        }
        cvvField.clear();
        amountField.getStyleClass().remove("invalid");
        amountError.setText("");
        paymentMethodGroup.selectToggle(null);
        fundraiserCombo.getSelectionModel().select(FundraiserOption.GENERAL);
    }
}
