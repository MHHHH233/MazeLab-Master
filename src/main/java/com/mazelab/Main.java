package com.mazelab;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;

/**
 * Main application entry point for MazeLab: Algorithmic Search Command Center.
 * Boots the JavaFX desktop application, loads FXML layout, applies dark command-center CSS,
 * and configures minimum window dimensions.
 */
public class Main extends Application {

    public static final String APP_TITLE = "MazeLab // Algorithmic Search Command Center";
    public static final double MIN_STAGE_WIDTH = 1024.0;
    public static final double MIN_STAGE_HEIGHT = 768.0;
    public static final double DEFAULT_STAGE_WIDTH = 1280.0;
    public static final double DEFAULT_STAGE_HEIGHT = 840.0;

    @Override
    public void start(Stage primaryStage) throws Exception {
        URL fxmlUrl = getClass().getResource("/com/mazelab/view/main-view.fxml");
        if (fxmlUrl == null) {
            throw new IllegalStateException("Required FXML layout not found: /com/mazelab/view/main-view.fxml");
        }

        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent root = loader.load();

        Scene scene = new Scene(root, DEFAULT_STAGE_WIDTH, DEFAULT_STAGE_HEIGHT);

        URL cssUrl = getClass().getResource("/com/mazelab/css/mazelab.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }

        primaryStage.setTitle(APP_TITLE);
        primaryStage.setMinWidth(MIN_STAGE_WIDTH);
        primaryStage.setMinHeight(MIN_STAGE_HEIGHT);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    /**
     * Standard Java application launcher.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
