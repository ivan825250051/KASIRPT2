package main.java.view;

import java.io.InputStream;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import main.java.util.ResourceHelper;

public class Main extends Application {
    @Override
    public void start(Stage primaryStage) {
        try {
            FXMLLoader loader = new FXMLLoader();
            Parent root = ResourceHelper.loadFxml(loader, "/resources/login_form.fxml");

            Scene scene = new Scene(root);
            String cssUrl = ResourceHelper.resolveUrlString("/resources/css/style.css");
            if (cssUrl != null) {
                scene.getStylesheets().add(cssUrl);
            }

            try (InputStream iconStream = ResourceHelper.openResourceStream("/resources/logo.png")) {
                if (iconStream != null) {
                    primaryStage.getIcons().add(new Image(iconStream));
                }
            }

            primaryStage.setTitle("Login - Aplikasi Rock Pizza");
            primaryStage.setScene(scene);
            primaryStage.setMaximized(true);
            primaryStage.show();
        } catch (Exception e) {
            e.printStackTrace();
            Throwable rootCause = e;
            while (rootCause.getCause() != null) {
                rootCause = rootCause.getCause();
            }
            Alert alert = new Alert(Alert.AlertType.ERROR, "Gagal memulai aplikasi: " + rootCause.toString());
            alert.setTitle("Error - Rock Pizza");
            alert.setHeaderText(null);
            alert.showAndWait();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}