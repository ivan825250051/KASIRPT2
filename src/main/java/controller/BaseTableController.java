package main.java.controller;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.stage.Window;
import main.java.util.UiHelper;

public abstract class BaseTableController {
    public abstract void refreshData();
    protected abstract Scene getActiveScene();

    protected Window getActiveWindow() {
        Scene scene = getActiveScene();
        return scene != null ? scene.getWindow() : null;
    }

    protected void showAlert(String title, String msg) {
        UiHelper.showWarningAlert(getActiveWindow(), title, msg);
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
        return text != null ? text.trim() : "";
    }

    protected String safeLower(String text) {
        return safeTrim(text).toLowerCase();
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

    protected ColumnConstraints fixedColumn(double width, HPos alignment) {
        ColumnConstraints col = new ColumnConstraints(width, width, width);
        if (alignment != null) {
            col.setHalignment(alignment);
        }
        return col;
    }

    protected ColumnConstraints rangedColumn(double min, double pref, double max, HPos alignment) {
        ColumnConstraints col = new ColumnConstraints(min, pref, max);
        if (alignment != null) {
            col.setHalignment(alignment);
        }
        return col;
    }

    protected ColumnConstraints growingColumn(double min, double pref) {
        ColumnConstraints col = new ColumnConstraints(min, pref, Double.MAX_VALUE);
        col.setHgrow(Priority.ALWAYS);
        return col;
    }

    protected GridPane createRowCardGrid(ColumnConstraints... columns) {
        GridPane grid = new GridPane();
        grid.setHgap(10.0);
        grid.setAlignment(Pos.CENTER_LEFT);
        grid.getStyleClass().add("menu-row-card");
        grid.getColumnConstraints().addAll(columns);
        return grid;
    }

    protected TextField createReadOnlyTextField(String text, boolean center) {
        TextField field = new TextField(text != null ? text : "");
        field.setEditable(false);
        field.setFocusTraversable(false);
        if (center) {
            field.setAlignment(Pos.CENTER);
        }
        field.setMaxWidth(Double.MAX_VALUE);
        field.getStyleClass().add("menu-id-readonly");
        return field;
    }

    protected void centerVertically(Node... nodes) {
        for (Node node : nodes) {
            GridPane.setValignment(node, VPos.CENTER);
        }
    }

    protected <T> T findInListByGrid(List<T> items, Function<T, GridPane> gridExtractor, GridPane targetGrid) {
        if (items == null || targetGrid == null) {
            return null;
        }
        for (T item : items) {
            if (item != null && gridExtractor.apply(item) == targetGrid) {
                return item;
            }
        }
        return null;
    }

    public Object findRowItemByGrid(GridPane targetGrid) {
        return null;
    }

    public int indexOfRowItem(Object rowItem) {
        return -1;
    }

    public void removeRowItem(Object rowItem) {
    }

    public void insertRowItem(int index, Object rowItem) {
    }

    public PengelolaUndoManager.UndoBinding getUndoBinding() {
        return null;
    }

    public PengelolaUndoManager.DeleteItemInfo buildDeleteItemInfo(GridPane targetGrid) {
        return null;
    }
}