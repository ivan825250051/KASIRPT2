package main.java.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import main.java.database.StrukDAO;
import main.java.model.Struk;
import main.java.util.ReceiptPrinterService;
import main.java.util.SessionManager;
import main.java.util.UiHelper;
import main.java.util.VoiceAnnouncementService;

public class RiwayatStrukController extends BaseTableController {

    private static final String[] STATUS_BADGE_CLASSES = {
            "menu-id-readonly", "badge-success", "badge-danger"
    };

    @FXML
    private VBox riwayatPane;
    @FXML
    private HBox riwayatHeaderBar;
    @FXML
    private Label riwayatTitleLabel;
    @FXML
    private Label riwayatSubtitleLabel;
    @FXML
    private GridPane riwayatHeaderGrid;
    @FXML
    private TextField searchRiwayatField;
    @FXML
    private VBox riwayatListContainer;

    private final StrukDAO strukDAO = new StrukDAO();
    private final List<RiwayatRowItem> riwayatRowItems = new ArrayList<>();

    private String currentViewMode = "RIWAYAT";

    private static class RiwayatRowItem {
        String idTransaksi;
        String kasirName;
        String pelangganFormatted;
        String totalText;
        double totalHarga;
        String searchKey;
        GridPane container;
    }

    @FXML
    public void initialize() {
        strukDAO.ensureSudahDiambilColumn();
        addSearchListener(searchRiwayatField, this::filterRiwayatRows);
    }

    public void setViewMode(String mode) {
        this.currentViewMode = mode;
        if ("RIWAYAT".equalsIgnoreCase(mode)) {
            VoiceAnnouncementService.warmUp();
        }
        updateRiwayatHeaderLabels();
        syncRiwayatHeaderGrid();
        refreshData();
    }

    private boolean isPengelolaMode() {
        return "KELOLA_TRANSAKSI".equalsIgnoreCase(currentViewMode) || SessionManager.isPengelola();
    }

    private boolean isMemberMode() {
        return "RIWAYAT_MEMBER".equalsIgnoreCase(currentViewMode) || SessionManager.isMember();
    }

    @Override
    protected Scene getActiveScene() {
        return riwayatPane != null ? riwayatPane.getScene() : null;
    }

    @Override
    public Object findRowItemByGrid(GridPane targetGrid) {
        return findInListByGrid(riwayatRowItems, r -> r.container, targetGrid);
    }

    @Override
    public int indexOfRowItem(Object rowItem) {
        return rowItem instanceof RiwayatRowItem ? riwayatRowItems.indexOf(rowItem) : -1;
    }

    @Override
    public void removeRowItem(Object rowItem) {
        if (rowItem instanceof RiwayatRowItem) {
            riwayatRowItems.remove(rowItem);
        }
    }

    @Override
    public void insertRowItem(int index, Object rowItem) {
        if (rowItem instanceof RiwayatRowItem && !riwayatRowItems.contains(rowItem)) {
            int clamped = Math.min(Math.max(0, index), riwayatRowItems.size());
            riwayatRowItems.add(clamped, (RiwayatRowItem) rowItem);
        }
    }

    @Override
    public PengelolaUndoManager.UndoBinding getUndoBinding() {
        return new PengelolaUndoManager.UndoBinding(
                riwayatPane, riwayatHeaderBar, searchRiwayatField, riwayatListContainer,
                null, null, "TRANSAKSI");
    }

    @Override
    public PengelolaUndoManager.DeleteItemInfo buildDeleteItemInfo(GridPane targetGrid) {
        Object found = findRowItemByGrid(targetGrid);
        if (!(found instanceof RiwayatRowItem)) {
            return null;
        }
        RiwayatRowItem row = (RiwayatRowItem) found;
        String badgeText = "🧾  " + row.idTransaksi + "  •  " + row.pelangganFormatted + " (" + row.totalText + ")";
        return new PengelolaUndoManager.DeleteItemInfo(
                row.idTransaksi,
                "Hapus Riwayat Transaksi?",
                badgeText,
                "Apakah Anda yakin ingin menghapus transaksi tersebut?");
    }

    @FXML
    @Override
    public void refreshData() {
        try {
            refreshRiwayatList();
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    private void updateRiwayatHeaderLabels() {
        if (isPengelolaMode()) {
            if (riwayatTitleLabel != null) {
                riwayatTitleLabel.setText("KELOLA TRANSAKSI KASIR");
            }
            if (riwayatSubtitleLabel != null) {
                riwayatSubtitleLabel.setText("Daftar seluruh transaksi dari masing-masing kasir");
            }
        } else if (isMemberMode()) {
            if (riwayatTitleLabel != null) {
                riwayatTitleLabel.setText("RIWAYAT PESANAN SAYA");
            }
            if (riwayatSubtitleLabel != null) {
                riwayatSubtitleLabel.setText("Daftar seluruh riwayat pesanan Anda sebagai member");
            }
        } else {
            if (riwayatTitleLabel != null) {
                riwayatTitleLabel.setText("RIWAYAT TRANSAKSI");
            }
            if (riwayatSubtitleLabel != null) {
                riwayatSubtitleLabel.setText("Daftar transaksi yang Anda layani");
            }
        }
    }

    private void syncRiwayatHeaderGrid() {
        if (riwayatHeaderGrid == null) {
            return;
        }
        riwayatHeaderGrid.getColumnConstraints().clear();
        riwayatHeaderGrid.getChildren().clear();

        if (isMemberMode()) {
            riwayatHeaderGrid.getColumnConstraints().addAll(
                    rangedColumn(155.0, 165.0, 175.0, null),
                    rangedColumn(130.0, 140.0, 150.0, HPos.CENTER),
                    rangedColumn(135.0, 155.0, 180.0, null),
                    rangedColumn(110.0, 120.0, 130.0, HPos.CENTER),
                    growingColumn(180.0, 230.0),
                    fixedColumn(120.0, HPos.CENTER),
                    fixedColumn(125.0, HPos.CENTER));
            addHeaderLabels(riwayatHeaderGrid, "ID Transaksi", "Waktu", "Pelanggan & Meja",
                    "Total Bayar", "Rincian Pesanan", "Detail Struk", "Status Pesanan");
        } else if (isPengelolaMode()) {
            riwayatHeaderGrid.getColumnConstraints().addAll(
                    rangedColumn(145.0, 155.0, 165.0, null),
                    rangedColumn(125.0, 135.0, 145.0, HPos.CENTER),
                    rangedColumn(70.0, 80.0, 90.0, HPos.CENTER),
                    rangedColumn(130.0, 150.0, 175.0, null),
                    rangedColumn(105.0, 115.0, 125.0, HPos.CENTER),
                    growingColumn(160.0, 210.0),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(55.0, HPos.CENTER));
            addHeaderLabels(riwayatHeaderGrid, "ID Transaksi", "Waktu", "Kasir", "Pelanggan & Meja",
                    "Total Bayar", "Rincian Pesanan", "Detail Struk", "Status", "Hapus");
        } else {
            riwayatHeaderGrid.getColumnConstraints().addAll(
                    rangedColumn(145.0, 155.0, 165.0, null),
                    rangedColumn(125.0, 135.0, 145.0, HPos.CENTER),
                    rangedColumn(70.0, 80.0, 90.0, HPos.CENTER),
                    rangedColumn(130.0, 150.0, 175.0, null),
                    rangedColumn(105.0, 115.0, 125.0, HPos.CENTER),
                    growingColumn(160.0, 210.0),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(120.0, HPos.CENTER),
                    fixedColumn(70.0, HPos.CENTER));
            addHeaderLabels(riwayatHeaderGrid, "ID Transaksi", "Waktu", "Kasir", "Pelanggan & Meja",
                    "Total Bayar", "Rincian Pesanan", "Detail Struk", "Panggil", "Diambil");
        }
    }

    private void addHeaderLabels(GridPane grid, String... titles) {
        for (int i = 0; i < titles.length; i++) {
            Label lbl = new Label(titles[i]);
            lbl.getStyleClass().add("col-header-label");
            grid.add(lbl, i, 0);
        }
    }

    private void updateStrukDiambilAsync(String idTransaksi, boolean sudahDiambil) {
        Thread t = new Thread(() -> {
            try {
                strukDAO.updateSudahDiambil(idTransaksi, sudahDiambil);
            } catch (Exception ignored) {
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void handleDeleteStruk(Struk s) {
        if (s == null || s.getIdTransaksi() == null) {
            return;
        }
        try {
            strukDAO.deleteStruk(s.getIdTransaksi());
            refreshRiwayatList();
        } catch (SQLException e) {
            showAlert("Gagal Menghapus Transaksi", e.getMessage());
        }
    }

    private void refreshRiwayatList() throws SQLException {
        if (riwayatListContainer == null) {
            return;
        }
        riwayatListContainer.getChildren().clear();
        riwayatRowItems.clear();

        boolean memberMode = isMemberMode();
        boolean pengelolaMode = isPengelolaMode();
        syncRiwayatHeaderGrid();

        String activeMemberId = (SessionManager.getActiveMember() != null
                && SessionManager.getActiveMember().getIdPelanggan() != null)
                        ? SessionManager.getActiveMember().getIdPelanggan().trim().toUpperCase()
                        : "";
        String activeKasirUsername = (SessionManager.getActiveKasir() != null
                && SessionManager.getActiveKasir().getUsername() != null)
                        ? SessionManager.getActiveKasir().getUsername().trim()
                        : "";

        for (Struk s : strukDAO.getAllStruk()) {
            if (memberMode) {
                String idPel = (s.getPelanggan() != null && s.getPelanggan().getIdPelanggan() != null)
                        ? s.getPelanggan().getIdPelanggan().trim().toUpperCase()
                        : "";
                if (activeMemberId.isEmpty() || !activeMemberId.equalsIgnoreCase(idPel)) {
                    continue;
                }
            } else if (!pengelolaMode) {
                String kasirStruk = s.getNamaKasir().trim();
                if (!activeKasirUsername.isEmpty() && !kasirStruk.equalsIgnoreCase(activeKasirUsername)) {
                    continue;
                }
            }

            riwayatRowItems.add(createRiwayatRow(s, s.isSudahDiambil(), memberMode, pengelolaMode));
        }

        filterRiwayatRows(searchRiwayatField != null ? searchRiwayatField.getText() : "");
    }

    private void filterRiwayatRows(String keyword) {
        if (riwayatListContainer == null) {
            return;
        }
        String lower = safeLower(keyword);
        riwayatListContainer.getChildren().clear();

        if (isPengelolaMode()) {
            Map<String, List<RiwayatRowItem>> groupedByKasir = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (RiwayatRowItem row : riwayatRowItems) {
                if (lower.isEmpty() || row.searchKey.contains(lower)) {
                    String kName = (row.kasirName != null && !row.kasirName.isEmpty()) ? row.kasirName : "Lainnya";
                    groupedByKasir.computeIfAbsent(kName, k -> new ArrayList<>()).add(row);
                }
            }

            for (Map.Entry<String, List<RiwayatRowItem>> entry : groupedByKasir.entrySet()) {
                List<RiwayatRowItem> rows = entry.getValue();
                double totalOmzetKasir = 0;
                for (RiwayatRowItem r : rows) {
                    totalOmzetKasir += r.totalHarga;
                }
                riwayatListContainer.getChildren()
                        .add(createKasirGroupHeader(entry.getKey(), rows.size(), totalOmzetKasir));
                for (RiwayatRowItem r : rows) {
                    riwayatListContainer.getChildren().add(r.container);
                }
            }
        } else {
            for (RiwayatRowItem row : riwayatRowItems) {
                if (lower.isEmpty() || row.searchKey.contains(lower)) {
                    riwayatListContainer.getChildren().add(row.container);
                }
            }
        }

        if (riwayatListContainer.getChildren().isEmpty()) {
            String emptyMsg;
            if (isPengelolaMode()) {
                emptyMsg = "Tidak ada data transaksi kasir yang ditemukan";
            } else if (isMemberMode()) {
                emptyMsg = "Belum ada riwayat pesanan untuk akun member Anda";
            } else {
                emptyMsg = "Belum ada data riwayat struk transaksi untuk akun kasir Anda";
            }
            Label emptyLbl = new Label(emptyMsg);
            emptyLbl.getStyleClass().add("empty-state-label");
            riwayatListContainer.getChildren().add(emptyLbl);
        }
    }

    private HBox createKasirGroupHeader(String kasirName, int jumlahTransaksi, double totalOmzet) {
        HBox box = new HBox(12.0);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("kasir-group-header");

        Label nameLbl = new Label("👤 KASIR: " + kasirName.toUpperCase());
        nameLbl.getStyleClass().add("kasir-group-title");

        Label countBadge = new Label(jumlahTransaksi + " Transaksi");
        countBadge.getStyleClass().add("kasir-group-count");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label omzetLbl = new Label("Total Transaksi Kasir: " + UiHelper.formatRupiah(totalOmzet));
        omzetLbl.getStyleClass().add("kasir-group-omzet");

        box.getChildren().addAll(nameLbl, countBadge, spacer, omzetLbl);
        return box;
    }

    private RiwayatRowItem createRiwayatRow(Struk s, boolean sudahDiambilAwal, boolean isMemberMode,
            boolean isPengelolaMode) {
        RiwayatRowItem item = new RiwayatRowItem();

        String idTrx = s.getIdTransaksi() != null ? s.getIdTransaksi() : "-";
        String waktu = s.getWaktu() != null ? s.getWaktu() : "-";
        String kasir = s.getNamaKasir();
        String pelanggan = s.getFormattedPelanggan();
        double totalVal = s.getTotalHarga();
        String totalText = UiHelper.formatRupiah(totalVal);

        item.idTransaksi = idTrx;
        item.kasirName = kasir;
        item.pelangganFormatted = pelanggan;
        item.totalText = totalText;
        item.totalHarga = totalVal;

        String rawPesanan = s.getRingkasanPesanan();
        String formattedPesanan = rawPesanan.replace(", ", "\n• ");
        if (!formattedPesanan.startsWith("• ") && !formattedPesanan.equals("-")) {
            formattedPesanan = "• " + formattedPesanan;
        }

        GridPane grid = new GridPane();
        grid.setHgap(10.0);
        grid.setAlignment(Pos.CENTER_LEFT);
        grid.getStyleClass().add("menu-row-card");

        Label idLbl = UiHelper.createReadOnlyLabel(idTrx, false);
        Label waktuLbl = UiHelper.createReadOnlyLabel(waktu, true);
        Label pelangganLbl = UiHelper.createReadOnlyLabel(pelanggan, false);
        Label totalLbl = UiHelper.createReadOnlyLabel(totalText, true);
        UiHelper.setSingleStyleClass(totalLbl, "badge-success", STATUS_BADGE_CLASSES);
        Label pesananLbl = UiHelper.createReadOnlyLabel(formattedPesanan, false);

        Button btnCetak = new Button("Lihat & Cetak");
        btnCetak.setGraphic(UiHelper.createSvgIcon(UiHelper.PRINTER_ICON_PATH, 0.62, "btn-icon-accent"));
        btnCetak.setGraphicTextGap(6.0);
        btnCetak.getStyleClass().add("add-paket-item-btn");
        btnCetak.setMaxWidth(Double.MAX_VALUE);
        btnCetak.setOnAction(e -> {
            Scene activeScene = getActiveScene();
            List<String> stylesheets = activeScene != null ? activeScene.getStylesheets() : null;
            ReceiptPrinterService.showPrintReceiptPopup(getActiveWindow(), stylesheets, s);
        });

        centerVertically(idLbl, waktuLbl, pelangganLbl, totalLbl, pesananLbl, btnCetak);

        if (isMemberMode) {
            item.searchKey = (idTrx + " " + waktu + " " + pelanggan + " " + rawPesanan).toLowerCase();
            grid.getColumnConstraints().addAll(
                    rangedColumn(155.0, 165.0, 175.0, null),
                    rangedColumn(130.0, 140.0, 150.0, HPos.CENTER),
                    rangedColumn(135.0, 155.0, 180.0, null),
                    rangedColumn(110.0, 120.0, 130.0, HPos.CENTER),
                    growingColumn(180.0, 230.0),
                    fixedColumn(120.0, HPos.CENTER),
                    fixedColumn(125.0, HPos.CENTER));

            Label statusAmbilLbl = createStatusDiambilBadge(sudahDiambilAwal);
            centerVertically(statusAmbilLbl);

            grid.add(idLbl, 0, 0);
            grid.add(waktuLbl, 1, 0);
            grid.add(pelangganLbl, 2, 0);
            grid.add(totalLbl, 3, 0);
            grid.add(pesananLbl, 4, 0);
            grid.add(btnCetak, 5, 0);
            grid.add(statusAmbilLbl, 6, 0);
        } else if (isPengelolaMode) {
            item.searchKey = (idTrx + " " + waktu + " " + kasir + " " + pelanggan + " " + rawPesanan).toLowerCase();
            grid.getColumnConstraints().addAll(
                    rangedColumn(145.0, 155.0, 165.0, null),
                    rangedColumn(125.0, 135.0, 145.0, HPos.CENTER),
                    rangedColumn(70.0, 80.0, 90.0, HPos.CENTER),
                    rangedColumn(130.0, 150.0, 175.0, null),
                    rangedColumn(105.0, 115.0, 125.0, HPos.CENTER),
                    growingColumn(160.0, 210.0),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(55.0, HPos.CENTER));

            Label kasirLbl = UiHelper.createReadOnlyLabel(kasir, true);
            Label statusAmbilLbl = createStatusDiambilBadge(sudahDiambilAwal);
            Button deleteBtn = UiHelper.createTrashButton(() -> handleDeleteStruk(s));
            centerVertically(kasirLbl, statusAmbilLbl, deleteBtn);

            grid.add(idLbl, 0, 0);
            grid.add(waktuLbl, 1, 0);
            grid.add(kasirLbl, 2, 0);
            grid.add(pelangganLbl, 3, 0);
            grid.add(totalLbl, 4, 0);
            grid.add(pesananLbl, 5, 0);
            grid.add(btnCetak, 6, 0);
            grid.add(statusAmbilLbl, 7, 0);
            grid.add(deleteBtn, 8, 0);
        } else {
            item.searchKey = (idTrx + " " + waktu + " " + kasir + " " + pelanggan + " " + rawPesanan).toLowerCase();
            grid.getColumnConstraints().addAll(
                    rangedColumn(145.0, 155.0, 165.0, null),
                    rangedColumn(125.0, 135.0, 145.0, HPos.CENTER),
                    rangedColumn(70.0, 80.0, 90.0, HPos.CENTER),
                    rangedColumn(130.0, 150.0, 175.0, null),
                    rangedColumn(105.0, 115.0, 125.0, HPos.CENTER),
                    growingColumn(160.0, 210.0),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(120.0, HPos.CENTER),
                    fixedColumn(70.0, HPos.CENTER));

            Label kasirLbl = UiHelper.createReadOnlyLabel(kasir, true);

            Button btnPanggil = new Button("Panggil");
            btnPanggil.setMaxWidth(Double.MAX_VALUE);
            btnPanggil.setMinWidth(Region.USE_PREF_SIZE);
            VoiceAnnouncementService.bindButton(idTrx, btnPanggil);
            btnPanggil.setDisable(sudahDiambilAwal);
            btnPanggil.setOnAction(e -> VoiceAnnouncementService.panggilPesanan(s, btnPanggil));

            CheckBox cbDiambil = new CheckBox();
            cbDiambil.setSelected(sudahDiambilAwal);
            cbDiambil.selectedProperty().addListener((obs, oldVal, newVal) -> {
                btnPanggil.setDisable(newVal);
                if (newVal) {
                    VoiceAnnouncementService.batalkanAntrean(idTrx);
                }
                s.setSudahDiambil(newVal);
                updateStrukDiambilAsync(idTrx, newVal);
            });

            centerVertically(kasirLbl, btnPanggil, cbDiambil);

            grid.add(idLbl, 0, 0);
            grid.add(waktuLbl, 1, 0);
            grid.add(kasirLbl, 2, 0);
            grid.add(pelangganLbl, 3, 0);
            grid.add(totalLbl, 4, 0);
            grid.add(pesananLbl, 5, 0);
            grid.add(btnCetak, 6, 0);
            grid.add(btnPanggil, 7, 0);
            grid.add(cbDiambil, 8, 0);
        }

        item.container = grid;
        return item;
    }

    private Label createStatusDiambilBadge(boolean sudahDiambil) {
        Label statusAmbilLbl = UiHelper.createReadOnlyLabel(sudahDiambil ? "Sudah Diambil" : "Belum Diambil", true);
        UiHelper.setSingleStyleClass(statusAmbilLbl, sudahDiambil ? "badge-success" : "badge-danger",
                STATUS_BADGE_CLASSES);
        return statusAmbilLbl;
    }
}