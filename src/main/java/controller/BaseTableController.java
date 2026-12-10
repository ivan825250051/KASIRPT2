package main.java.controller;

import java.util.List;
import java.util.function.Function;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

public abstract class BaseTableController extends BaseController {
    public abstract void refreshData();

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
}