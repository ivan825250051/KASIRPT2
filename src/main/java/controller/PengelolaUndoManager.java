package main.java.controller;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import main.java.database.BackupCategory;
import main.java.database.UndoBackupDAO;
import main.java.util.DialogMode;
import main.java.util.ModalDialogHelper;
import main.java.util.UiComponentFactory;

public class PengelolaUndoManager {
    private static final String[] HISTORY_BTN_CLASSES = {
            "history-btn", "history-btn-enabled"
    };
    private static final String PROP_UNDO_FLUSHER = "undo_flusher";

    private final UndoBackupDAO undoBackupDAO = new UndoBackupDAO();

    private interface UndoableAction {
        void undo();

        void redo();
    }

    public static class UndoBinding {
        public final Parent targetPane;
        public final HBox topHeaderBar;
        public final Node insertBeforeNode;
        public final VBox listContainer;
        public final Button addRowButton;
        public final Button updateButton;
        public final BackupCategory category;

        public UndoBinding(
                Parent targetPane,
                HBox topHeaderBar,
                Node insertBeforeNode,
                VBox listContainer,
                Button addRowButton,
                Button updateButton,
                BackupCategory category) {
            this.targetPane = targetPane;
            this.topHeaderBar = topHeaderBar;
            this.insertBeforeNode = insertBeforeNode;
            this.listContainer = listContainer;
            this.addRowButton = addRowButton;
            this.updateButton = updateButton;
            this.category = category;
        }
    }

    public static class DeleteItemInfo {
        public final String primaryKey;
        public final String dialogTitle;
        public final String badgeText;
        public final String messageText;

        public DeleteItemInfo(String primaryKey, String dialogTitle, String badgeText, String messageText) {
            this.primaryKey = primaryKey != null ? primaryKey : "";
            this.dialogTitle = dialogTitle != null ? dialogTitle : "Konfirmasi Hapus Data";
            this.badgeText = badgeText != null ? badgeText : "";
            this.messageText = messageText != null ? messageText : "";
        }
    }

    public <R extends TableRowItem> void attach(UndoableTableController<R> controller) {
        if (controller == null) {
            return;
        }
        UndoBinding binding = controller.getUndoBinding();
        if (binding == null || binding.targetPane == null || binding.listContainer == null) {
            return;
        }

        Parent targetPane = binding.targetPane;
        VBox listContainer = binding.listContainer;
        BackupCategory category = binding.category;

        Deque<UndoableAction> undoStack = new ArrayDeque<>();
        Deque<UndoableAction> redoStack = new ArrayDeque<>();
        AtomicBoolean isApplying = new AtomicBoolean(false);
        List<WeakReference<TextField>> trackedTextFields = new ArrayList<>();

        Runnable flushAllPending = () -> flushPendingTextFields(trackedTextFields);

        Button btnUndo = createHistoryButton("↶ Undo", "Batalkan perubahan terakhir (Ctrl+Z)");
        Button btnRedo = createHistoryButton("↷ Redo", "Ulangi perubahan terakhir (Ctrl+Y)");

        Runnable updateButtonState = () -> {
            btnUndo.setDisable(undoStack.isEmpty());
            btnRedo.setDisable(redoStack.isEmpty());
            applyHistoryButtonStyle(btnUndo, !undoStack.isEmpty());
            applyHistoryButtonStyle(btnRedo, !redoStack.isEmpty());
        };
        updateButtonState.run();

        btnUndo.setOnAction(e -> {
            flushAllPending.run();
            if (undoStack.isEmpty()) {
                return;
            }
            isApplying.set(true);
            try {
                UndoableAction action = undoStack.pop();
                action.undo();
                redoStack.push(action);
            } finally {
                isApplying.set(false);
                updateButtonState.run();
            }
        });

        btnRedo.setOnAction(e -> {
            flushAllPending.run();
            if (redoStack.isEmpty()) {
                return;
            }
            isApplying.set(true);
            try {
                UndoableAction action = redoStack.pop();
                action.redo();
                undoStack.push(action);
            } finally {
                isApplying.set(false);
                updateButtonState.run();
            }
        });

        KeyCombination ctrlZ = new KeyCodeCombination(KeyCode.Z, KeyCombination.CONTROL_DOWN);
        KeyCombination ctrlY = new KeyCodeCombination(KeyCode.Y, KeyCombination.CONTROL_DOWN);
        targetPane.addEventFilter(KeyEvent.KEY_PRESSED, ev -> {
            if (ctrlZ.match(ev)) {
                btnUndo.fire();
                ev.consume();
            } else if (ctrlY.match(ev)) {
                btnRedo.fire();
                ev.consume();
            }
        });

        HBox topHeaderBar = binding.topHeaderBar;
        if (topHeaderBar != null && topHeaderBar.getProperties().get("undo_redo_injected") == null) {
            topHeaderBar.getProperties().put("undo_redo_injected", Boolean.TRUE);
            HBox historyBox = new HBox(6.0, btnUndo, btnRedo);
            historyBox.setAlignment(Pos.CENTER_LEFT);

            int insertIdx = binding.insertBeforeNode != null
                    ? topHeaderBar.getChildren().indexOf(binding.insertBeforeNode)
                    : -1;
            if (insertIdx >= 0) {
                topHeaderBar.getChildren().add(insertIdx, historyBox);
            } else {
                topHeaderBar.getChildren().add(historyBox);
            }
        }

        if (binding.addRowButton != null && binding.addRowButton.getProperties().get("add_btn_hooked") == null) {
            binding.addRowButton.getProperties().put("add_btn_hooked", Boolean.TRUE);
            hookAddRowButton(binding.addRowButton, listContainer, controller,
                    undoStack, redoStack, isApplying, updateButtonState);
        }

        if (binding.updateButton != null && binding.updateButton.getProperties().get("update_btn_hooked") == null) {
            binding.updateButton.getProperties().put("update_btn_hooked", Boolean.TRUE);
            hookUpdateDatabaseButton(binding.updateButton, controller, undoStack, redoStack,
                    flushAllPending, updateButtonState);
        }

        Runnable scanAndHookRows = () -> {
            trackedTextFields.removeIf(ref -> ref.get() == null);
            for (Node rowNode : listContainer.getChildren()) {
                if (rowNode instanceof GridPane) {
                    hookRowGrid((GridPane) rowNode, listContainer, controller, category,
                            undoStack, redoStack, isApplying, trackedTextFields, updateButtonState);
                }
            }
        };
        scanAndHookRows.run();

        listContainer.getChildren().addListener((ListChangeListener<Node>) change -> Platform.runLater(scanAndHookRows));
    }

    private void flushPendingTextFields(List<WeakReference<TextField>> trackedTextFields) {
        Iterator<WeakReference<TextField>> it = trackedTextFields.iterator();
        while (it.hasNext()) {
            TextField tf = it.next().get();
            if (tf == null) {
                it.remove();
                continue;
            }
            if (tf.getScene() != null) {
                Object flusher = tf.getProperties().get(PROP_UNDO_FLUSHER);
                if (flusher instanceof Runnable) {
                    ((Runnable) flusher).run();
                }
            }
        }
    }

    private <R extends TableRowItem> void hookUpdateDatabaseButton(
            Button updateBtn,
            UndoableTableController<R> controller,
            Deque<UndoableAction> undoStack,
            Deque<UndoableAction> redoStack,
            Runnable flushAllPending,
            Runnable updateButtonState) {

        EventHandler<ActionEvent> originalUpdateHandler = updateBtn.getOnAction();
        if (originalUpdateHandler == null) {
            return;
        }

        updateBtn.setOnAction(event -> {
            flushAllPending.run();

            Stage ownerStage = updateBtn.getScene() != null ? (Stage) updateBtn.getScene().getWindow() : null;
            boolean confirmed = ModalDialogHelper.showDialog(
                    ownerStage,
                    DialogMode.UPDATE,
                    "Yakin update seluruh baris di database saat ini?",
                    "⚠  Anda tidak dapat membatalkan perubahan ini dengan Undo",
                    null);
            if (!confirmed) {
                return;
            }

            originalUpdateHandler.handle(event);
            // Hanya bersihkan riwayat Undo/Redo jika validasi & penyimpanan ke database berhasil
            if (controller.isLastUpdateSucceeded()) {
                undoStack.clear();
                redoStack.clear();
                updateButtonState.run();
            }
        });
    }

    private <R extends TableRowItem> void hookAddRowButton(
            Button addBtn,
            VBox listContainer,
            UndoableTableController<R> controller,
            Deque<UndoableAction> undoStack,
            Deque<UndoableAction> redoStack,
            AtomicBoolean isApplying,
            Runnable pushCallback) {

        EventHandler<ActionEvent> originalHandler = addBtn.getOnAction();
        if (originalHandler == null) {
            return;
        }

        addBtn.setOnAction(event -> {
            Set<Node> beforeNodes = Collections.newSetFromMap(new IdentityHashMap<>());
            beforeNodes.addAll(listContainer.getChildren());

            originalHandler.handle(event);
            if (isApplying.get()) {
                return;
            }

            GridPane addedGrid = null;
            for (Node n : listContainer.getChildren()) {
                if (!beforeNodes.contains(n) && n instanceof GridPane) {
                    addedGrid = (GridPane) n;
                    break;
                }
            }

            if (addedGrid != null) {
                final GridPane targetGrid = addedGrid;
                final R rowItemObj = controller.findRowItemByGrid(targetGrid);

                undoStack.push(new UndoableAction() {
                    @Override
                    public void undo() {
                        listContainer.getChildren().remove(targetGrid);
                        if (rowItemObj != null) {
                            controller.removeRowItem(rowItemObj);
                        }
                    }

                    @Override
                    public void redo() {
                        if (!listContainer.getChildren().contains(targetGrid)) {
                            listContainer.getChildren().add(0, targetGrid);
                        }
                        if (rowItemObj != null) {
                            controller.insertRowItem(0, rowItemObj);
                        }
                    }
                });
                redoStack.clear();
                pushCallback.run();
            }
        });
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private <R extends TableRowItem> void hookRowGrid(
            GridPane rowGrid,
            VBox listContainer,
            UndoableTableController<R> controller,
            BackupCategory category,
            Deque<UndoableAction> undoStack,
            Deque<UndoableAction> redoStack,
            AtomicBoolean isApplying,
            List<WeakReference<TextField>> trackedTextFields,
            Runnable pushCallback) {

        if (rowGrid.getProperties().get("row_hooked") != null) {
            return;
        }
        rowGrid.getProperties().put("row_hooked", Boolean.TRUE);

        for (Node n : collectAllDescendantNodes(rowGrid)) {
            if (n instanceof TextField) {
                TextField tf = (TextField) n;
                if (tf.isEditable() && !tf.getStyleClass().contains("menu-id-readonly")) {
                    hookEditableTextField(tf, undoStack, redoStack, isApplying, trackedTextFields, pushCallback);
                }
            } else if (n instanceof CheckBox) {
                CheckBox cb = (CheckBox) n;
                cb.selectedProperty().addListener((obs, oldVal, newVal) -> {
                    if (isApplying.get() || oldVal == null || newVal == null || oldVal.equals(newVal)) {
                        return;
                    }
                    undoStack.push(new UndoableAction() {
                        @Override
                        public void undo() {
                            cb.setSelected(oldVal);
                        }

                        @Override
                        public void redo() {
                            cb.setSelected(newVal);
                        }
                    });
                    redoStack.clear();
                    pushCallback.run();
                });
            } else if (n instanceof ComboBox) {
                ComboBox combo = (ComboBox) n;
                combo.valueProperty().addListener((obs, oldVal, newVal) -> {
                    if (isApplying.get()) {
                        return;
                    }
                    if (oldVal == null && newVal == null) {
                        return;
                    }
                    if (oldVal != null && oldVal.equals(newVal)) {
                        return;
                    }
                    undoStack.push(new UndoableAction() {
                        @Override
                        public void undo() {
                            combo.setValue(oldVal);
                        }

                        @Override
                        public void redo() {
                            combo.setValue(newVal);
                        }
                    });
                    redoStack.clear();
                    pushCallback.run();
                });
            } else if (n instanceof Button) {
                Button btn = (Button) n;
                if (btn.getStyleClass().contains("trash-btn") && btn.getProperties().get("trash_hooked") == null) {
                    btn.getProperties().put("trash_hooked", Boolean.TRUE);
                    hookTrashButton(btn, rowGrid, listContainer, controller, category,
                            undoStack, redoStack, isApplying, pushCallback);
                }
            }
        }
    }

    private void hookEditableTextField(
            TextField tf,
            Deque<UndoableAction> undoStack,
            Deque<UndoableAction> redoStack,
            AtomicBoolean isApplying,
            List<WeakReference<TextField>> trackedTextFields,
            Runnable pushCallback) {

        final String[] committedVal = { tf.getText() != null ? tf.getText() : "" };
        PauseTransition debounce = new PauseTransition(Duration.millis(320));

        Runnable commitChange = () -> {
            debounce.stop();
            String current = tf.getText() != null ? tf.getText() : "";
            String prev = committedVal[0];
            if (!current.equals(prev)) {
                committedVal[0] = current;
                undoStack.push(new UndoableAction() {
                    @Override
                    public void undo() {
                        committedVal[0] = prev;
                        tf.setText(prev);
                    }

                    @Override
                    public void redo() {
                        committedVal[0] = current;
                        tf.setText(current);
                    }
                });
                redoStack.clear();
                pushCallback.run();
            }
        };

        tf.getProperties().put(PROP_UNDO_FLUSHER, commitChange);
        trackedTextFields.add(new WeakReference<>(tf));
        debounce.setOnFinished(e -> commitChange.run());

        tf.textProperty().addListener((obs, oldVal, newVal) -> {
            if (isApplying.get()) {
                committedVal[0] = newVal != null ? newVal : "";
                debounce.stop();
                return;
            }
            debounce.playFromStart();
        });

        tf.focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
            if (wasFocused && !isNowFocused && !isApplying.get()) {
                commitChange.run();
            }
        });
    }

    private <R extends TableRowItem> void hookTrashButton(
            Button trashBtn,
            GridPane rowGrid,
            VBox listContainer,
            UndoableTableController<R> controller,
            BackupCategory category,
            Deque<UndoableAction> undoStack,
            Deque<UndoableAction> redoStack,
            AtomicBoolean isApplying,
            Runnable pushCallback) {

        EventHandler<ActionEvent> originalDeleteHandler = trashBtn.getOnAction();
        if (originalDeleteHandler == null) {
            return;
        }

        trashBtn.setOnAction(event -> {
            DeleteItemInfo info = controller.buildDeleteItemInfo(rowGrid);
            if (info == null) {
                info = new DeleteItemInfo("", "Konfirmasi Hapus Data", "", "Apakah Anda yakin ingin menghapus data tersebut?");
            }
            Stage ownerStage = trashBtn.getScene() != null ? (Stage) trashBtn.getScene().getWindow() : null;
            boolean confirmed = ModalDialogHelper.showDialog(
                    ownerStage, DialogMode.DELETE, info.dialogTitle, info.badgeText, info.messageText);
            if (!confirmed) {
                return;
            }

            final int vboxIdx = listContainer.getChildren().indexOf(rowGrid);
            final R rowItemObj = controller.findRowItemByGrid(rowGrid);
            final int ctrlIdx = rowItemObj != null ? controller.indexOfRowItem(rowItemObj) : 0;
            final UndoBackupDAO.RecordBackup dbBackup = undoBackupDAO.captureBeforeDelete(category, info.primaryKey);

            originalDeleteHandler.handle(event);

            if (category != BackupCategory.TRANSAKSI && listContainer.getChildren().contains(rowGrid)) {
                return;
            }
            if (isApplying.get()) {
                return;
            }

            undoStack.push(new UndoableAction() {
                @Override
                public void undo() {
                    if (dbBackup != null && dbBackup.existedInDb()) {
                        undoBackupDAO.restore(dbBackup);
                    }
                    if (category == BackupCategory.TRANSAKSI) {
                        controller.refreshData();
                        return;
                    }
                    if (rowItemObj != null) {
                        controller.insertRowItem(ctrlIdx, rowItemObj);
                    }
                    if (!listContainer.getChildren().contains(rowGrid)) {
                        int idx = Math.min(Math.max(0, vboxIdx), listContainer.getChildren().size());
                        listContainer.getChildren().add(idx, rowGrid);
                    }
                }

                @Override
                public void redo() {
                    if (dbBackup != null && dbBackup.existedInDb()) {
                        undoBackupDAO.delete(dbBackup);
                    }
                    if (category == BackupCategory.TRANSAKSI) {
                        controller.refreshData();
                        return;
                    }
                    if (rowItemObj != null) {
                        controller.removeRowItem(rowItemObj);
                    }
                    listContainer.getChildren().remove(rowGrid);
                }
            });
            redoStack.clear();
            pushCallback.run();
        });
    }

    private Button createHistoryButton(String text, String tooltipText) {
        Button btn = new Button(text);
        btn.setTooltip(new Tooltip(tooltipText));
        btn.setFocusTraversable(false);
        applyHistoryButtonStyle(btn, false);
        return btn;
    }

    private void applyHistoryButtonStyle(Button btn, boolean enabled) {
        UiComponentFactory.setSingleStyleClass(btn, enabled ? "history-btn-enabled" : "history-btn",
                HISTORY_BTN_CLASSES);
    }

    private List<Node> collectAllDescendantNodes(Parent parent) {
        List<Node> result = new ArrayList<>();
        for (Node child : parent.getChildrenUnmodifiable()) {
            result.add(child);
            if (child instanceof Parent) {
                result.addAll(collectAllDescendantNodes((Parent) child));
            }
        }
        return result;
    }
}