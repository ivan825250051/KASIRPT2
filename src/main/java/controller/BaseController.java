package main.java.controller;

import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Window;
import main.java.util.FormatUtil;
import main.java.util.ModalDialogHelper;

public abstract class BaseController {
    protected abstract Scene getActiveScene();

    protected Window getActiveWindow() {
        Scene scene = getActiveScene();
        return scene != null ? scene.getWindow() : null;
    }

    protected void showAlert(String title, String msg) {
        ModalDialogHelper.showWarningAlert(getActiveWindow(), title, msg);
    }

    protected void setPaneVisible(Node pane, boolean visible) {
        if (pane != null) {
            pane.setVisible(visible);
            pane.setManaged(visible);
        }
    }

    protected void setStatusText(Label label, String text) {
        if (label != null) {
            label.setText(text);
        }
    }

    protected String safeTrim(String text) {
        return FormatUtil.safeTrim(text);
    }

    protected String safeLower(String text) {
        return FormatUtil.safeLower(text);
    }

    protected void clearSearchIfPresent(TextField field) {
        if (field != null && !field.getText().isEmpty()) {
            field.clear();
        }
    }

    protected void addSearchListener(TextField field, Consumer<String> filterAction) {
        if (field != null) {
            field.textProperty().addListener((obs, oldVal, newVal) -> filterAction.accept(newVal));
        }
    }
}