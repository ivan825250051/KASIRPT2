package main.java.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import main.java.database.MenuDAO;
import main.java.database.VoucherDAO;
import main.java.model.Menu;
import main.java.model.Pelanggan;
import main.java.model.Voucher;
import main.java.util.UiHelper;
import main.java.util.VoucherBarcodeDialog;

public class KelolaVoucherController extends BaseTableController {
    private static final String[] BADGE_CLASSES = {
            "menu-id-readonly", "badge-success", "badge-danger"
    };

    @FXML
    private VBox pengelolaVoucherPane;
    @FXML
    private HBox voucherHeaderBar;
    @FXML
    private TextField searchVoucherField;
    @FXML
    private Button btnTambahVoucher;
    @FXML
    private ScrollPane voucherScrollPane;
    @FXML
    private VBox voucherListContainer;
    @FXML
    private Label statusVoucherLabel;
    @FXML
    private Button btnUpdateVouchers;

    private final VoucherDAO voucherDAO = new VoucherDAO();
    private final MenuDAO menuDAO = new MenuDAO();
    private final ObservableList<Menu> menuTersediaList = FXCollections.observableArrayList();
    private final List<VoucherRowItem> voucherRowItems = new ArrayList<>();

    private static class VoucherRowItem {
        String originalKode;
        String originalMenuId;
        boolean currentStatus;
        Pelanggan originalPelanggan;
        GridPane container;
        TextField kodeField;
        ComboBox<Menu> menuBox;
    }

    @FXML
    public void initialize() {
        voucherDAO.ensureOwnerColumn();
        addSearchListener(searchVoucherField, this::filterVoucherRows);
        refreshData();
    }

    @Override
    protected Scene getActiveScene() {
        return pengelolaVoucherPane != null ? pengelolaVoucherPane.getScene() : null;
    }

    @Override
    public Object findRowItemByGrid(GridPane targetGrid) {
        return findInListByGrid(voucherRowItems, r -> r.container, targetGrid);
    }

    @Override
    public int indexOfRowItem(Object rowItem) {
        return rowItem instanceof VoucherRowItem ? voucherRowItems.indexOf(rowItem) : -1;
    }

    @Override
    public void removeRowItem(Object rowItem) {
        if (rowItem instanceof VoucherRowItem) {
            voucherRowItems.remove(rowItem);
        }
    }

    @Override
    public void insertRowItem(int index, Object rowItem) {
        if (rowItem instanceof VoucherRowItem && !voucherRowItems.contains(rowItem)) {
            int clamped = Math.min(Math.max(0, index), voucherRowItems.size());
            voucherRowItems.add(clamped, (VoucherRowItem) rowItem);
        }
    }

    @Override
    public PengelolaUndoManager.UndoBinding getUndoBinding() {
        return new PengelolaUndoManager.UndoBinding(
                pengelolaVoucherPane, voucherHeaderBar, searchVoucherField, voucherListContainer,
                btnTambahVoucher, btnUpdateVouchers, "VOUCHER");
    }

    @Override
    public PengelolaUndoManager.DeleteItemInfo buildDeleteItemInfo(GridPane targetGrid) {
        Object found = findRowItemByGrid(targetGrid);
        if (!(found instanceof VoucherRowItem)) {
            return null;
        }
        VoucherRowItem row = (VoucherRowItem) found;
        String kodeVoucher = safeTrim(row.kodeField.getText());
        String primaryKey = (row.originalKode != null && !row.originalKode.trim().isEmpty())
                ? row.originalKode.trim()
                : kodeVoucher;
        Menu selectedMenu = row.menuBox.getValue();
        String menuLabel = selectedMenu != null ? selectedMenu.toString().trim() : "";
        String labelKode = !kodeVoucher.isEmpty() ? kodeVoucher : "(Voucher Baru)";
        String badgeText = "🎟  " + labelKode + (!menuLabel.isEmpty() ? "  •  " + menuLabel : "");
        return new PengelolaUndoManager.DeleteItemInfo(
                primaryKey,
                "Hapus Voucher Hadiah?",
                badgeText,
                "Apakah Anda yakin ingin menghapus voucher tersebut?");
    }

    private void setupPengelolaMenuComboFormat(ComboBox<Menu> combo) {
        UiHelper.configureDownwardDropdown(combo);
        combo.setPromptText("-- Pilih Menu Hadiah --");
        combo.setCellFactory(param -> new ListCell<Menu>() {
            @Override
            protected void updateItem(Menu item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.getId() + " - " + item.getNama() + " (" + UiHelper.formatRupiah(item.getHarga()) + ")");
                }
            }
        });
        combo.setButtonCell(new ListCell<Menu>() {
            @Override
            protected void updateItem(Menu item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText("-- Pilih Menu Hadiah --");
                } else {
                    setText(item.getId() + " - " + item.getNama());
                }
            }
        });
    }

    @FXML
    @Override
    public void refreshData() {
        setStatusText(statusVoucherLabel, "");
        if (voucherListContainer == null) {
            return;
        }
        voucherListContainer.getChildren().clear();
        voucherRowItems.clear();

        try {
            List<Menu> allMenus = menuDAO.getAllMenu();
            menuTersediaList.clear();
            for (Menu m : allMenus) {
                if (m.getStatus()) {
                    menuTersediaList.add(m);
                }
            }

            for (Voucher v : voucherDAO.getAllVouchers()) {
                voucherRowItems.add(createVoucherRow(v));
            }
            filterVoucherRows(searchVoucherField != null ? searchVoucherField.getText() : "");
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    private void filterVoucherRows(String keyword) {
        if (voucherListContainer == null) {
            return;
        }
        String lowerKeyword = safeLower(keyword);
        voucherListContainer.getChildren().clear();

        for (VoucherRowItem row : voucherRowItems) {
            String kode = safeLower(row.kodeField.getText());
            Menu selectedMenu = row.menuBox.getValue();
            String namaMenu = selectedMenu != null ? safeLower(selectedMenu.getNama()) : "";
            String idMenu = selectedMenu != null ? safeLower(selectedMenu.getId()) : "";

            if (lowerKeyword.isEmpty() || kode.contains(lowerKeyword)
                    || namaMenu.contains(lowerKeyword) || idMenu.contains(lowerKeyword)) {
                voucherListContainer.getChildren().add(row.container);
            }
        }
    }

    @FXML
    private void handleTambahBarisVoucher() {
        setStatusText(statusVoucherLabel, "");
        clearSearchIfPresent(searchVoucherField);

        VoucherRowItem newRow = createVoucherRow(null);
        voucherRowItems.add(0, newRow);
        voucherListContainer.getChildren().add(0, newRow.container);

        voucherScrollPane.setVvalue(0.0);
        newRow.menuBox.requestFocus();
    }

    private GridPane createVoucherRowGridPane() {
        return createRowCardGrid(
                rangedColumn(180.0, 200.0, 220.0, null),
                growingColumn(220.0, 320.0),
                fixedColumn(130.0, HPos.CENTER),
                fixedColumn(115.0, HPos.CENTER),
                fixedColumn(50.0, HPos.CENTER));
    }

    private VoucherRowItem createVoucherRow(Voucher voucher) {
        VoucherRowItem item = new VoucherRowItem();
        Menu initialMenu = voucher != null ? voucher.getMenu() : null;
        boolean sudahDipakai = voucher != null && voucher.getIsUsed();

        item.originalKode = voucher != null ? voucher.getKodeVoucher() : null;
        item.originalMenuId = initialMenu != null ? initialMenu.getId() : null;
        item.currentStatus = sudahDipakai;
        item.originalPelanggan = voucher != null ? voucher.getPelanggan() : null;

        GridPane grid = createVoucherRowGridPane();
        TextField kodeField = createReadOnlyTextField("", false);

        ComboBox<Menu> menuBox = new ComboBox<>(menuTersediaList);
        menuBox.setPrefWidth(320.0);
        menuBox.setMaxWidth(Double.MAX_VALUE);
        menuBox.getStyleClass().add("menu-input");
        setupPengelolaMenuComboFormat(menuBox);

        TextField statusField = createReadOnlyTextField(sudahDipakai ? "Sudah" : "Belum", true);
        UiHelper.setSingleStyleClass(statusField, sudahDipakai ? "badge-success" : "badge-danger", BADGE_CLASSES);

        if (voucher != null) {
            kodeField.setText(voucher.getKodeVoucher());
            if (initialMenu != null) {
                Menu matched = null;
                for (Menu m : menuTersediaList) {
                    if (m.getId().equalsIgnoreCase(initialMenu.getId())) {
                        matched = m;
                        break;
                    }
                }
                menuBox.setValue(matched != null ? matched : initialMenu);
            }
        } else {
            kodeField.setText(VoucherBarcodeDialog.generateKodeVoucher("NEW"));
            menuBox.setValue(null);
        }

        menuBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && item.originalKode == null) {
                kodeField.setText(VoucherBarcodeDialog.generateKodeVoucher(newVal.getId()));
            }
        });

        Button barcodeBtn = new Button("Lihat Barcode");
        barcodeBtn.getStyleClass().add("add-paket-item-btn");
        barcodeBtn.setMaxWidth(Double.MAX_VALUE);
        barcodeBtn.setOnAction(e -> {
            Menu selectedMenu = menuBox.getValue();
            if (selectedMenu == null) {
                showAlert("Pilih Menu Hadiah",
                        "Silakan pilih Menu Hadiah terlebih dahulu sebelum membuka barcode!");
                return;
            }
            Voucher tempVoucher = new Voucher(kodeField.getText().trim(), selectedMenu,
                    item.currentStatus, item.originalPelanggan);
            VoucherBarcodeDialog.show(getActiveWindow(), tempVoucher, selectedMenu);
        });

        Button deleteBtn = UiHelper.createTrashButton(() -> handleDeleteVoucherRow(item));
        centerVertically(kodeField, menuBox, statusField, barcodeBtn, deleteBtn);

        grid.add(kodeField, 0, 0);
        grid.add(menuBox, 1, 0);
        grid.add(statusField, 2, 0);
        grid.add(barcodeBtn, 3, 0);
        grid.add(deleteBtn, 4, 0);

        item.container = grid;
        item.kodeField = kodeField;
        item.menuBox = menuBox;
        return item;
    }

    private void handleDeleteVoucherRow(VoucherRowItem item) {
        if (item.originalKode != null && !item.originalKode.trim().isEmpty()) {
            try {
                voucherDAO.deleteVoucher(item.originalKode);
                setStatusText(statusVoucherLabel, "Voucher " + item.originalKode + " berhasil dihapus");
            } catch (SQLException e) {
                showAlert("Gagal Menghapus", e.getMessage());
                return;
            }
        }
        voucherRowItems.remove(item);
        voucherListContainer.getChildren().remove(item.container);
    }

    @FXML
    private void handleUpdateAllVouchers() {
        setStatusText(statusVoucherLabel, "");

        for (VoucherRowItem row : voucherRowItems) {
            String kode = safeTrim(row.kodeField.getText());
            Menu selectedMenu = row.menuBox.getValue();
            if (selectedMenu == null) {
                showAlert("Data Belum Lengkap",
                        "Silakan pilih '-- Pilih Menu Hadiah --' pada voucher " + kode + "!");
                row.menuBox.requestFocus();
                return;
            }
        }

        try {
            int updatedCount = 0;
            for (VoucherRowItem row : voucherRowItems) {
                String kode = row.kodeField.getText().trim();
                Menu selectedMenu = row.menuBox.getValue();

                if (row.originalKode == null || row.originalKode.isEmpty()) {
                    voucherDAO.saveVoucher(new Voucher(kode, selectedMenu, false));
                    row.originalKode = kode;
                    row.originalMenuId = selectedMenu.getId();
                    updatedCount++;
                } else if (row.originalMenuId == null
                        || !row.originalMenuId.equalsIgnoreCase(selectedMenu.getId())) {
                    voucherDAO.updateVoucherMenu(row.originalKode, selectedMenu.getId());
                    row.originalKode = kode;
                    row.originalMenuId = selectedMenu.getId();
                    updatedCount++;
                }
            }

            if (updatedCount > 0) {
                refreshData();
                setStatusText(statusVoucherLabel,
                        "Perubahan berhasil disimpan (" + updatedCount + " baris diperbarui)!");
            } else {
                setStatusText(statusVoucherLabel, "Tidak ada perubahan voucher yang perlu disimpan");
            }
        } catch (SQLException e) {
            showAlert("Gagal Menyimpan Voucher", e.getMessage());
        }
    }
}