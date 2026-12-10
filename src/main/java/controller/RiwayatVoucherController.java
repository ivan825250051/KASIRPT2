package main.java.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import main.java.database.VoucherDAO;
import main.java.model.Menu;
import main.java.model.Pelanggan;
import main.java.model.Voucher;
import main.java.util.SessionManager;
import main.java.util.UiHelper;
import main.java.util.VoucherBarcodeDialog;

public class RiwayatVoucherController extends BaseTableController {
    private static final String[] BADGE_CLASSES = {
            "menu-id-readonly", "badge-success", "badge-danger"
    };

    @FXML
    private VBox memberHistoryPane;
    @FXML
    private TextField searchHistoryField;
    @FXML
    private VBox memberHistoryListContainer;

    private final VoucherDAO voucherDAO = new VoucherDAO();
    private final List<HistoryRowItem> historyRowItems = new ArrayList<>();

    private static class HistoryRowItem {
        String searchKey;
        GridPane container;
    }

    @FXML
    public void initialize() {
        voucherDAO.ensureOwnerColumn();
        addSearchListener(searchHistoryField, this::filterHistoryRows);
        refreshData();
    }

    @Override
    protected Scene getActiveScene() {
        return memberHistoryPane != null ? memberHistoryPane.getScene() : null;
    }

    @FXML
    @Override
    public void refreshData() {
        if (memberHistoryListContainer == null) {
            return;
        }
        memberHistoryListContainer.getChildren().clear();
        historyRowItems.clear();

        Pelanggan active = SessionManager.getActiveMember();
        if (active == null) {
            return;
        }

        try {
            String myId = safeTrim(active.getIdPelanggan()).toUpperCase();
            for (Voucher v : voucherDAO.getAllVouchers()) {
                String kode = safeTrim(v.getKodeVoucher()).toUpperCase();
                String ownerId = safeTrim(v.getIdPelanggan()).toUpperCase();
                if (!kode.isEmpty() && myId.equals(ownerId)) {
                    historyRowItems.add(createMemberHistoryRow(v));
                }
            }
            filterHistoryRows(searchHistoryField != null ? searchHistoryField.getText() : "");
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    private void filterHistoryRows(String keyword) {
        if (memberHistoryListContainer == null) {
            return;
        }
        String lower = safeLower(keyword);
        memberHistoryListContainer.getChildren().clear();

        for (HistoryRowItem row : historyRowItems) {
            if (lower.isEmpty() || row.searchKey.contains(lower)) {
                memberHistoryListContainer.getChildren().add(row.container);
            }
        }

        if (memberHistoryListContainer.getChildren().isEmpty()) {
            Label emptyLbl = new Label("Belum ada riwayat penukaran voucher untuk akun Anda");
            emptyLbl.getStyleClass().add("empty-state-label");
            memberHistoryListContainer.getChildren().add(emptyLbl);
        }
    }

    private HistoryRowItem createMemberHistoryRow(Voucher voucher) {
        HistoryRowItem item = new HistoryRowItem();
        Menu hadiah = voucher.getMenu();
        boolean isUsed = voucher.getIsUsed();

        String kode = voucher.getKodeVoucher() != null ? voucher.getKodeVoucher() : "-";
        String namaMenu = voucher.getNamaMenu();
        int nilaiPoin = hadiah != null ? Math.round(hadiah.getHarga()) : 0;

        item.searchKey = (kode + " " + namaMenu).toLowerCase();

        GridPane grid = createRowCardGrid(
                rangedColumn(180.0, 200.0, 220.0, null),
                growingColumn(200.0, 280.0),
                rangedColumn(150.0, 170.0, 190.0, HPos.CENTER),
                fixedColumn(140.0, HPos.CENTER),
                fixedColumn(125.0, HPos.CENTER));

        TextField kodeField = createReadOnlyTextField(kode, false);
        TextField menuField = createReadOnlyTextField(namaMenu, false);
        TextField poinField = createReadOnlyTextField(UiHelper.formatNumber(nilaiPoin) + " Poin", true);

        TextField statusField = createReadOnlyTextField(isUsed ? "Sudah Dipakai" : "Belum Dipakai", true);
        UiHelper.setSingleStyleClass(statusField, isUsed ? "badge-danger" : "badge-success", BADGE_CLASSES);

        Button barcodeBtn = new Button("Lihat Barcode");
        barcodeBtn.getStyleClass().add("add-paket-item-btn");
        barcodeBtn.setMaxWidth(Double.MAX_VALUE);
        barcodeBtn.setOnAction(e -> VoucherBarcodeDialog.show(getActiveWindow(), voucher, hadiah));

        grid.add(kodeField, 0, 0);
        grid.add(menuField, 1, 0);
        grid.add(poinField, 2, 0);
        grid.add(statusField, 3, 0);
        grid.add(barcodeBtn, 4, 0);

        item.container = grid;
        return item;
    }
}