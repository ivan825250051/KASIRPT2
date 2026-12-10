package main.java.controller;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.layout.GridPane;

public abstract class EditableTableController<R extends TableRowItem>
        extends BaseTableController implements UndoableTableController<R> {

    protected final List<R> rowItems = new ArrayList<>();
    private boolean lastUpdateSucceeded = true;

    protected void markUpdateResult(boolean succeeded) {
        this.lastUpdateSucceeded = succeeded;
    }

    @Override
    public boolean isLastUpdateSucceeded() {
        return lastUpdateSucceeded;
    }

    @Override
    public R findRowItemByGrid(GridPane targetGrid) {
        return findInListByGrid(rowItems, TableRowItem::getContainer, targetGrid);
    }

    @Override
    public int indexOfRowItem(R rowItem) {
        return rowItem != null ? rowItems.indexOf(rowItem) : -1;
    }

    @Override
    public void removeRowItem(R rowItem) {
        if (rowItem != null) {
            rowItems.remove(rowItem);
        }
    }

    @Override
    public void insertRowItem(int index, R rowItem) {
        if (rowItem != null && !rowItems.contains(rowItem)) {
            int clamped = Math.min(Math.max(0, index), rowItems.size());
            rowItems.add(clamped, rowItem);
        }
    }
}