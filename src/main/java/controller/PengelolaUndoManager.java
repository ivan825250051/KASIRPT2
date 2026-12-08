package main.java.controller;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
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
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import main.java.database.UndoBackupDAO;
import main.java.util.UiHelper;

public class PengelolaUndoManager {
    private final UndoBackupDAO undoBackupDAO = new UndoBackupDAO();

    private interface UndoableAction {
        void undo();

        void redo();
    }

    private static class DeleteItemInfo {
        String primaryKey = "";
        String dialogTitle = "Konfirmasi Hapus Data";
        String badgeText = "";
        String messageText = "";
    }

    public void attach(Parent rootContent, BaseTableController controller, String category) {
        Node activePane = findActivePane(rootContent);
        if (!(activePane instanceof Parent)) {
            return;
        }
        Parent targetPane = (Parent) activePane;

        Deque<UndoableAction> undoStack = new ArrayDeque<>();
        Deque<UndoableAction> redoStack = new ArrayDeque<>();
        AtomicBoolean isApplying = new AtomicBoolean(false);
        List<Runnable> pendingFlushers = new ArrayList<>();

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
            for (Runnable flush : new ArrayList<>(pendingFlushers)) {
                flush.run();
            }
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
            for (Runnable flush : new ArrayList<>(pendingFlushers)) {
                flush.run();
            }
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

        HBox topHeaderBar = findTopHeaderBarWithSearch(targetPane);
        if (topHeaderBar != null && topHeaderBar.getProperties().get("undo_redo_injected") == null) {
            topHeaderBar.getProperties().put("undo_redo_injected", Boolean.TRUE);
            HBox historyBox = new HBox(6.0, btnUndo, btnRedo);
            historyBox.setAlignment(Pos.CENTER_LEFT);

            int searchIdx = -1;
            for (int i = 0; i < topHeaderBar.getChildren().size(); i++) {
                if (topHeaderBar.getChildren().get(i) instanceof TextField) {
                    searchIdx = i;
                    break;
                }
            }
            if (searchIdx >= 0) {
                topHeaderBar.getChildren().add(searchIdx, historyBox);
            } else {
                topHeaderBar.getChildren().add(historyBox);
            }
        }

        VBox listContainer = findListContainerInScrollPane(targetPane);
        if (listContainer == null) {
            return;
        }

        if (topHeaderBar != null) {
            for (Node child : topHeaderBar.getChildren()) {
                if (child instanceof Button) {
                    Button b = (Button) child;
                    String txt = b.getText() != null ? b.getText().trim() : "";
                    if (txt.startsWith("+") && b.getProperties().get("add_btn_hooked") == null) {
                        b.getProperties().put("add_btn_hooked", Boolean.TRUE);
                        hookAddRowButton(b, listContainer, controller, undoStack, redoStack, isApplying, updateButtonState);
                    }
                }
            }
        }

        for (Node node : collectAllDescendantNodes(targetPane)) {
            if (node instanceof Button) {
                Button btn = (Button) node;
                String txt = btn.getText() != null ? btn.getText().trim() : "";
                if ("Update".equalsIgnoreCase(txt) && btn.getProperties().get("update_btn_hooked") == null) {
                    btn.getProperties().put("update_btn_hooked", Boolean.TRUE);
                    hookUpdateDatabaseButton(btn, undoStack, redoStack, pendingFlushers, updateButtonState);
                }
            }
        }

        Runnable scanAndHookRows = () -> {
            for (Node rowNode : listContainer.getChildren()) {
                if (rowNode instanceof GridPane) {
                    hookRowGrid((GridPane) rowNode, listContainer, controller, category,
                            undoStack, redoStack, isApplying, pendingFlushers, updateButtonState);
                }
            }
        };
        scanAndHookRows.run();

        listContainer.getChildren().addListener((ListChangeListener<Node>) change -> Platform.runLater(scanAndHookRows));
    }

    private void hookUpdateDatabaseButton(
            Button updateBtn,
            Deque<UndoableAction> undoStack,
            Deque<UndoableAction> redoStack,
            List<Runnable> pendingFlushers,
            Runnable updateButtonState) {

        EventHandler<ActionEvent> originalUpdateHandler = updateBtn.getOnAction();
        if (originalUpdateHandler == null) {
            return;
        }

        updateBtn.setOnAction(event -> {
            for (Runnable flush : new ArrayList<>(pendingFlushers)) {
                flush.run();
            }

            Stage ownerStage = updateBtn.getScene() != null ? (Stage) updateBtn.getScene().getWindow() : null;
            boolean confirmed = UiHelper.showDialog(
                    ownerStage,
                    "UPDATE",
                    "Yakin update seluruh baris di database saat ini?",
                    "⚠  Anda tidak dapat membatalkan perubahan ini dengan Undo",
                    null);
            if (!confirmed) {
                return;
            }

            originalUpdateHandler.handle(event);
            undoStack.clear();
            redoStack.clear();
            updateButtonState.run();
        });
    }

    private void hookAddRowButton(
            Button addBtn,
            VBox listContainer,
            BaseTableController controller,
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
                final Object rowItemObj = controller != null ? controller.findRowItemByGrid(targetGrid) : null;

                undoStack.push(new UndoableAction() {
                    @Override
                    public void undo() {
                        listContainer.getChildren().remove(targetGrid);
                        if (controller != null && rowItemObj != null) {
                            controller.removeRowItem(rowItemObj);
                        }
                    }

                    @Override
                    public void redo() {
                        if (!listContainer.getChildren().contains(targetGrid)) {
                            listContainer.getChildren().add(0, targetGrid);
                        }
                        if (controller != null && rowItemObj != null) {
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
    private void hookRowGrid(
            GridPane rowGrid,
            VBox listContainer,
            BaseTableController controller,
            String category,
            Deque<UndoableAction> undoStack,
            Deque<UndoableAction> redoStack,
            AtomicBoolean isApplying,
            List<Runnable> pendingFlushers,
            Runnable pushCallback) {

        if (rowGrid.getProperties().get("row_hooked") != null) {
            return;
        }
        rowGrid.getProperties().put("row_hooked", Boolean.TRUE);

        for (Node n : collectAllDescendantNodes(rowGrid)) {
            if (n instanceof TextField) {
                TextField tf = (TextField) n;
                if (tf.isEditable() && !tf.getStyleClass().contains("menu-id-readonly")) {
                    hookEditableTextField(tf, undoStack, redoStack, isApplying, pendingFlushers, pushCallback);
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
            List<Runnable> pendingFlushers,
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

        pendingFlushers.add(commitChange);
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

    private void hookTrashButton(
            Button trashBtn,
            GridPane rowGrid,
            VBox listContainer,
            BaseTableController controller,
            String category,
            Deque<UndoableAction> undoStack,
            Deque<UndoableAction> redoStack,
            AtomicBoolean isApplying,
            Runnable pushCallback) {

        EventHandler<ActionEvent> originalDeleteHandler = trashBtn.getOnAction();
        if (originalDeleteHandler == null) {
            return;
        }

        trashBtn.setOnAction(event -> {
            DeleteItemInfo info = extractDeleteItemInfo(rowGrid, category);
            Stage ownerStage = trashBtn.getScene() != null ? (Stage) trashBtn.getScene().getWindow() : null;
            boolean confirmed = UiHelper.showDialog(
                    ownerStage, "DELETE", info.dialogTitle, info.badgeText, info.messageText);
            if (!confirmed) {
                return;
            }

            final int vboxIdx = listContainer.getChildren().indexOf(rowGrid);
            final Object rowItemObj = controller != null ? controller.findRowItemByGrid(rowGrid) : null;
            final int ctrlIdx = (controller != null && rowItemObj != null) ? controller.indexOfRowItem(rowItemObj) : 0;
            final UndoBackupDAO.RecordBackup dbBackup = undoBackupDAO.captureBeforeDelete(category, info.primaryKey);

            originalDeleteHandler.handle(event);

            if (!"TRANSAKSI".equals(category) && listContainer.getChildren().contains(rowGrid)) {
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
                    if ("TRANSAKSI".equals(category) && controller != null) {
                        controller.refreshData();
                        return;
                    }
                    if (controller != null && rowItemObj != null) {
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
                    if ("TRANSAKSI".equals(category) && controller != null) {
                        controller.refreshData();
                        return;
                    }
                    if (controller != null && rowItemObj != null) {
                        controller.removeRowItem(rowItemObj);
                    }
                    listContainer.getChildren().remove(rowGrid);
                }
            });
            redoStack.clear();
            pushCallback.run();
        });
    }

    private Node findActivePane(Parent root) {
        if (root instanceof StackPane) {
            for (Node child : ((StackPane) root).getChildren()) {
                if (child.isVisible()) {
                    return child;
                }
            }
        }
        return root;
    }

    private HBox findTopHeaderBarWithSearch(Parent pane) {
        for (Node child : pane.getChildrenUnmodifiable()) {
            if (child instanceof HBox) {
                HBox hbox = (HBox) child;
                for (Node sub : hbox.getChildren()) {
                    if (sub instanceof TextField) {
                        return hbox;
                    }
                }
            }
        }
        return null;
    }

    private VBox findListContainerInScrollPane(Parent pane) {
        for (Node child : pane.getChildrenUnmodifiable()) {
            if (child instanceof ScrollPane) {
                Node content = ((ScrollPane) child).getContent();
                if (content instanceof VBox) {
                    return (VBox) content;
                }
            }
        }
        return null;
    }

    private Button createHistoryButton(String text, String tooltipText) {
        Button btn = new Button(text);
        btn.setTooltip(new Tooltip(tooltipText));
        btn.setFocusTraversable(false);
        applyHistoryButtonStyle(btn, false);
        return btn;
    }

    private void applyHistoryButtonStyle(Button btn, boolean enabled) {
        if (enabled) {
            btn.setStyle(
                    "-fx-background-color: #2563eb; -fx-text-fill: #ffffff; -fx-border-color: #1d4ed8; "
                            + "-fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-weight: bold; "
                            + "-fx-font-size: 12px; -fx-padding: 6 12 6 12; -fx-cursor: hand;");
        } else {
            btn.setStyle(
                    "-fx-background-color: #dbeafe; -fx-text-fill: #2563eb; -fx-border-color: #93c5fd; "
                            + "-fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-weight: bold; "
                            + "-fx-font-size: 12px; -fx-padding: 6 12 6 12; -fx-opacity: 0.85;");
        }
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

    private DeleteItemInfo extractDeleteItemInfo(GridPane rowGrid, String category) {
        DeleteItemInfo info = new DeleteItemInfo();
        String[] cols = new String[10];
        for (int i = 0; i < cols.length; i++) {
            cols[i] = "";
        }

        for (Node child : rowGrid.getChildren()) {
            Integer colObj = GridPane.getColumnIndex(child);
            int col = colObj != null ? colObj : 0;
            if (col >= 0 && col < cols.length) {
                String extracted = extractReadableTextFromNode(child);
                if (!extracted.isEmpty()) {
                    cols[col] = extracted;
                }
            }
        }

        if ("MENU".equals(category)) {
            String idMenu = cols[1];
            String namaMenu = cols[2];
            String harga = cols[3];
            info.primaryKey = idMenu;
            info.dialogTitle = "Hapus Menu Restoran?";
            String labelNama = !namaMenu.isEmpty() ? namaMenu : "(Menu Baru)";
            String hargaFormatted = UiHelper.formatNumericString(harga);
            info.badgeText = "🍕  " + labelNama + " (" + idMenu + ")"
                    + (!hargaFormatted.isEmpty() ? "  •  Rp " + hargaFormatted : "");
            info.messageText = "Apakah Anda yakin ingin menghapus menu tersebut?";
        } else if ("MEMBER".equals(category)) {
            String idMember = cols[0];
            String namaMember = cols[1];
            String meja = cols[3];
            String poin = cols[4];
            info.primaryKey = idMember;
            info.dialogTitle = "Hapus Akun Member?";
            String labelNama = !namaMember.isEmpty() ? namaMember : "(Member Baru)";
            String poinFormatted = UiHelper.formatNumericString(poin);
            info.badgeText = "👤  " + labelNama + " (" + idMember + ")"
                    + (!meja.isEmpty() ? "  •  Meja " + meja : "")
                    + (!poinFormatted.isEmpty() ? "  •  " + poinFormatted + " Poin" : "");
            info.messageText = "Apakah Anda yakin ingin menghapus akun member tersebut?";
        } else if ("KASIR".equals(category)) {
            String username = cols[0];
            info.primaryKey = username;
            info.dialogTitle = "Hapus Akun Kasir?";
            String labelUser = !username.isEmpty() ? username : "(Kasir Baru)";
            info.badgeText = "🔑  Username Kasir: " + labelUser;
            info.messageText = "Apakah Anda yakin ingin menghapus akun kasir tersebut?";
        } else if ("VOUCHER".equals(category)) {
            String kodeVoucher = cols[0];
            String menuVoucher = cols[1];
            info.primaryKey = kodeVoucher;
            info.dialogTitle = "Hapus Voucher Hadiah?";
            String labelKode = !kodeVoucher.isEmpty() ? kodeVoucher : "(Voucher Baru)";
            info.badgeText = "🎟  " + labelKode + (!menuVoucher.isEmpty() ? "  •  " + menuVoucher : "");
            info.messageText = "Apakah Anda yakin ingin menghapus voucher tersebut?";
        } else if ("TRANSAKSI".equals(category)) {
            String idTrx = cols[0];
            String pelanggan = cols[3];
            String total = cols[4];
            info.primaryKey = idTrx;
            info.dialogTitle = "Hapus Riwayat Transaksi?";
            info.badgeText = "🧾  " + idTrx + "  •  " + pelanggan + " (" + total + ")";
            info.messageText = "Apakah Anda yakin ingin menghapus transaksi tersebut?";
        }

        return info;
    }

    @SuppressWarnings("rawtypes")
    private String extractReadableTextFromNode(Node node) {
        if (node instanceof TextField) {
            String t = ((TextField) node).getText();
            return t != null ? t.trim() : "";
        }
        if (node instanceof Label) {
            String t = ((Label) node).getText();
            return t != null ? t.trim() : "";
        }
        if (node instanceof ComboBox) {
            Object val = ((ComboBox) node).getValue();
            return val != null ? val.toString().trim() : "";
        }
        if (node instanceof Parent) {
            for (Node sub : ((Parent) node).getChildrenUnmodifiable()) {
                if (sub instanceof TextField) {
                    String t = ((TextField) sub).getText();
                    if (t != null && !t.trim().isEmpty()) {
                        return t.trim();
                    }
                }
            }
        }
        return "";
    }
}