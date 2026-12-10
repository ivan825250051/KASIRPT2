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
import main.java.database.BackupCategory;
import main.java.database.StrukDAO;
import main.java.model.Struk;
import main.java.util.FormatUtil;
import main.java.util.IconPaths;
import main.java.util.ReceiptPrinterService;
import main.java.util.SessionManager;
import main.java.util.UiComponentFactory;
import main.java.util.VoiceAnnouncementService;

public class RiwayatStrukController extends EditableTableController<RiwayatStrukController.RiwayatRowItem> {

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
    private RiwayatViewMode currentViewMode = RiwayatViewMode.KASIR_RIWAYAT;

    public static class RiwayatRowItem implements TableRowItem {
        String idTransaksi;
        String kasirName;
        String pelangganFormatted;
        String totalText;
        double totalHarga;
        String searchKey;
        GridPane container;

        @Override
        public GridPane getContainer() {
            return container;
        }
    }

    @FXML
    public void initialize() {
        strukDAO.ensureSudahDiambilColumn();
        addSearchListener(searchRiwayatField, this::filterRiwayatRows);
    }

    public void setViewMode(RiwayatViewMode mode) {
        this.currentViewMode = mode != null ? mode : RiwayatViewMode.KASIR_RIWAYAT;
        if (this.currentViewMode == RiwayatViewMode.KASIR_RIWAYAT) {
            VoiceAnnouncementService.warmUp();
        }
        updateRiwayatHeaderLabels();
        syncRiwayatHeaderGrid();
        refreshData();
    }

    private RiwayatViewMode resolveEffectiveMode() {
        if (currentViewMode == RiwayatViewMode.KELOLA_TRANSAKSI || SessionManager.isPengelola()) {
            return RiwayatViewMode.KELOLA_TRANSAKSI;
        }
        if (currentViewMode == RiwayatViewMode.MEMBER_RIWAYAT || SessionManager.isMember()) {
            return RiwayatViewMode.MEMBER_RIWAYAT;
        }
        return RiwayatViewMode.KASIR_RIWAYAT;
    }

    @Override
    protected Scene getActiveScene() {
        return riwayatPane != null ? riwayatPane.getScene() : null;
    }

    @Override
    public PengelolaUndoManager.UndoBinding getUndoBinding() {
        return new PengelolaUndoManager.UndoBinding(
                riwayatPane, riwayatHeaderBar, searchRiwayatField, riwayatListContainer,
                null, null, BackupCategory.TRANSAKSI);
    }

    @Override
    public PengelolaUndoManager.DeleteItemInfo buildDeleteItemInfo(GridPane targetGrid) {
        RiwayatRowItem row = findRowItemByGrid(targetGrid);
        if (row == null) {
            return null;
        }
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
        RiwayatViewMode mode = resolveEffectiveMode();
        if (riwayatTitleLabel != null) {
            riwayatTitleLabel.setText(mode.getTitle());
        }
        if (riwayatSubtitleLabel != null) {
            riwayatSubtitleLabel.setText(mode.getSubtitle());
        }
    }

    private void applyRiwayatColumnLayout(GridPane grid, RiwayatViewMode mode) {
        grid.getColumnConstraints().clear();
        if (mode == RiwayatViewMode.MEMBER_RIWAYAT) {
            grid.getColumnConstraints().addAll(
                    rangedColumn(155.0, 165.0, 175.0, null),
                    rangedColumn(130.0, 140.0, 150.0, HPos.CENTER),
                    rangedColumn(135.0, 155.0, 180.0, null),
                    rangedColumn(110.0, 120.0, 130.0, HPos.CENTER),
                    growingColumn(180.0, 230.0),
                    fixedColumn(120.0, HPos.CENTER),
                    fixedColumn(125.0, HPos.CENTER));
        } else if (mode == RiwayatViewMode.KELOLA_TRANSAKSI) {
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
        } else {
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
        }
    }

    private void syncRiwayatHeaderGrid() {
        if (riwayatHeaderGrid == null) {
            return;
        }
        RiwayatViewMode mode = resolveEffectiveMode();
        riwayatHeaderGrid.getChildren().clear();
        applyRiwayatColumnLayout(riwayatHeaderGrid, mode);

        if (mode == RiwayatViewMode.MEMBER_RIWAYAT) {
            addHeaderLabels(riwayatHeaderGrid, "ID Transaksi", "Waktu", "Pelanggan & Meja",
                    "Total Bayar", "Rincian Pesanan", "Detail Struk", "Status Pesanan");
        } else if (mode == RiwayatViewMode.KELOLA_TRANSAKSI) {
            addHeaderLabels(riwayatHeaderGrid, "ID Transaksi", "Waktu", "Kasir", "Pelanggan & Meja",
                    "Total Bayar", "Rincian Pesanan", "Detail Struk", "Status", "Hapus");
        } else {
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
        }, "RockPizza-UpdateDiambil");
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
        rowItems.clear();

        RiwayatViewMode mode = resolveEffectiveMode();
        syncRiwayatHeaderGrid();

        List<Struk> strukList;
        if (mode == RiwayatViewMode.MEMBER_RIWAYAT) {
            String activeMemberId = (SessionManager.getActiveMember() != null
                    && SessionManager.getActiveMember().getIdPelanggan() != null)
                            ? SessionManager.getActiveMember().getIdPelanggan().trim()
                            : "";
            strukList = activeMemberId.isEmpty() ? new ArrayList<>() : strukDAO.getStrukByMember(activeMemberId);
        } else if (mode == RiwayatViewMode.KELOLA_TRANSAKSI) {
            strukList = strukDAO.getAllStruk();
        } else {
            String activeKasirUsername = (SessionManager.getActiveKasir() != null
                    && SessionManager.getActiveKasir().getUsername() != null)
                            ? SessionManager.getActiveKasir().getUsername().trim()
                            : "";
            strukList = strukDAO.getStrukByKasir(activeKasirUsername);
        }

        for (Struk s : strukList) {
            rowItems.add(createRiwayatRow(s, s.isSudahDiambil(), mode));
        }

        filterRiwayatRows(searchRiwayatField != null ? searchRiwayatField.getText() : "");
    }

    private void filterRiwayatRows(String keyword) {
        if (riwayatListContainer == null) {
            return;
        }
        String lower = safeLower(keyword);
        RiwayatViewMode mode = resolveEffectiveMode();
        riwayatListContainer.getChildren().clear();

        if (mode == RiwayatViewMode.KELOLA_TRANSAKSI) {
            Map<String, List<RiwayatRowItem>> groupedByKasir = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (RiwayatRowItem row : rowItems) {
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
            for (RiwayatRowItem row : rowItems) {
                if (lower.isEmpty() || row.searchKey.contains(lower)) {
                    riwayatListContainer.getChildren().add(row.container);
                }
            }
        }

        if (riwayatListContainer.getChildren().isEmpty()) {
            Label emptyLbl = new Label(mode.getEmptyMessage());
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

        Label omzetLbl = new Label("Total Transaksi Kasir: " + FormatUtil.formatRupiah(totalOmzet));
        omzetLbl.getStyleClass().add("kasir-group-omzet");

        box.getChildren().addAll(nameLbl, countBadge, spacer, omzetLbl);
        return box;
    }

    private RiwayatRowItem createRiwayatRow(Struk s, boolean sudahDiambilAwal, RiwayatViewMode mode) {
        RiwayatRowItem item = new RiwayatRowItem();

        String idTrx = s.getIdTransaksi() != null ? s.getIdTransaksi() : "-";
        String waktu = s.getWaktu() != null ? s.getWaktu() : "-";
        String kasir = s.getNamaKasir();
        String pelanggan = s.getFormattedPelanggan();
        double totalVal = s.getTotalHarga();
        String totalText = FormatUtil.formatRupiah(totalVal);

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

        GridPane grid = createRowCardGrid();
        applyRiwayatColumnLayout(grid, mode);

        Label idLbl = UiComponentFactory.createReadOnlyLabel(idTrx, false);
        Label waktuLbl = UiComponentFactory.createReadOnlyLabel(waktu, true);
        Label pelangganLbl = UiComponentFactory.createReadOnlyLabel(pelanggan, false);
        Label totalLbl = UiComponentFactory.createReadOnlyLabel(totalText, true);
        UiComponentFactory.setSingleStyleClass(totalLbl, "badge-success", STATUS_BADGE_CLASSES);
        Label pesananLbl = UiComponentFactory.createReadOnlyLabel(formattedPesanan, false);

        Button btnCetak = new Button("Lihat & Cetak");
        btnCetak.setGraphic(UiComponentFactory.createSvgIcon(IconPaths.PRINTER_ICON_PATH, 0.62, "btn-icon-accent"));
        btnCetak.setGraphicTextGap(6.0);
        btnCetak.getStyleClass().add("add-paket-item-btn");
        btnCetak.setMaxWidth(Double.MAX_VALUE);
        btnCetak.setOnAction(e -> {
            Scene activeScene = getActiveScene();
            List<String> stylesheets = activeScene != null ? activeScene.getStylesheets() : null;
            ReceiptPrinterService.showPrintReceiptPopup(getActiveWindow(), stylesheets, s);
        });

        centerVertically(idLbl, waktuLbl, pelangganLbl, totalLbl, pesananLbl, btnCetak);

        if (mode == RiwayatViewMode.MEMBER_RIWAYAT) {
            item.searchKey = (idTrx + " " + waktu + " " + pelanggan + " " + rawPesanan).toLowerCase();
            Label statusAmbilLbl = createStatusDiambilBadge(sudahDiambilAwal);
            centerVertically(statusAmbilLbl);

            grid.add(idLbl, 0, 0);
            grid.add(waktuLbl, 1, 0);
            grid.add(pelangganLbl, 2, 0);
            grid.add(totalLbl, 3, 0);
            grid.add(pesananLbl, 4, 0);
            grid.add(btnCetak, 5, 0);
            grid.add(statusAmbilLbl, 6, 0);
        } else if (mode == RiwayatViewMode.KELOLA_TRANSAKSI) {
            item.searchKey = (idTrx + " " + waktu + " " + kasir + " " + pelanggan + " " + rawPesanan).toLowerCase();
            Label kasirLbl = UiComponentFactory.createReadOnlyLabel(kasir, true);
            Label statusAmbilLbl = createStatusDiambilBadge(sudahDiambilAwal);
            Button deleteBtn = UiComponentFactory.createTrashButton(() -> handleDeleteStruk(s));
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
            Label kasirLbl = UiComponentFactory.createReadOnlyLabel(kasir, true);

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
        Label statusAmbilLbl = UiComponentFactory.createReadOnlyLabel(sudahDiambil ? "Sudah Diambil" : "Belum Diambil",
                true);
        UiComponentFactory.setSingleStyleClass(statusAmbilLbl, sudahDiambil ? "badge-success" : "badge-danger",
                STATUS_BADGE_CLASSES);
        return statusAmbilLbl;
    }
}