package com.nonprofit;

import com.nonprofit.controller.ShellController;
import com.nonprofit.repository.LookupRepository;
import com.nonprofit.service.AdminSetup;
import com.nonprofit.util.DatabaseConnection;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.net.URL;

public class App extends Application {

    private static final String STYLESHEET = "/com/nonprofit/css/athar.css";

    @Override
    public void init() {
        // Connect in the background, so the sign-in window opens at once; signing in waits for it
        Thread connect = new Thread(() -> {
            try {
                DatabaseConnection.getInstance();
                // The first start fills the lists that saved donations and requests refer to
                new LookupRepository().findFoodTypes();
                new LookupRepository().findClothingCategories();
                // Creates the first admin from db/.env if there is none yet
                AdminSetup.ensureAdminExists();
            } catch (Throwable t) {
                System.err.println("Notice: Database SessionFactory init deferred: " + t.getMessage());
            }
        }, "database-startup");
        connect.setDaemon(true);
        connect.start();
    }

    @Override
    public void start(Stage stage) throws Exception {
        // Open the Login / Signup screen first.
        // After successful authentication the LoginController swaps the root
        // of this scene to shell.fxml without creating a new window.
        Parent root = FXMLLoader.load(getClass().getResource("/com/nonprofit/view/login.fxml"));

        Scene scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource(STYLESHEET).toExternalForm());

        URL logo = getClass().getResource(ShellController.LOGO_PATH);
        if (logo != null) {
            try {
                stage.getIcons().add(new Image(logo.toExternalForm()));
            } catch (Exception ignored) {
            }
        }

        stage.setTitle("ATHAR – Sign In");
        // Set once here: no screen resizes the window, so it stays as the user leaves it
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        stage.setWidth(Math.min(1366, screen.getWidth()));
        stage.setHeight(Math.min(840, screen.getHeight())); // the sign-up form fits without scrolling
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        DatabaseConnection.shutdown();
    }
}
