package main.java.controller;

import javafx.scene.layout.GridPane;

public interface UndoableTableController<R extends TableRowItem> {
    void refreshData();
    R findRowItemByGrid(GridPane targetGrid);
    int indexOfRowItem(R rowItem);
    void removeRowItem(R rowItem);
    void insertRowItem(int index, R rowItem);
    PengelolaUndoManager.UndoBinding getUndoBinding();
    PengelolaUndoManager.DeleteItemInfo buildDeleteItemInfo(GridPane targetGrid);

    default boolean isLastUpdateSucceeded() {
        return true;
    }
}