package main.java.controller;

import java.io.File;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import main.java.database.MenuDAO;
import main.java.database.PersonDAO;
import main.java.database.VoucherDAO;
import main.java.model.Menu;
import main.java.model.MenuPaket;
import main.java.model.MenuSatuan;
import main.java.model.Pelanggan;
import main.java.model.Voucher;
import main.java.util.Code39BarcodeUtil;
import main.java.util.UiHelper;

public class VoucherTableController extends BaseTableController {
    @FXML
    private VBox memberVoucherPane;
    @FXML
    private VBox memberHistoryPane;
    @FXML
    private VBox memberCatalogPane;
    @FXML
    private VBox pengelolaVoucherPane;

    @FXML
    private Label lblMemberIdentity;
    @FXML
    private Label lblMemberPoinAktif;
    @FXML
    private Label lblMemberAkumulasi;
    @FXML
    private ComboBox<Menu> memberMenuComboBox;
    @FXML
    private TextField memberPoinButuhField;
    @FXML
    private Label lblSimulasiPoin;

    @FXML
    private TextField searchHistoryField;
    @FXML
    private VBox memberHistoryListContainer;

    @FXML
    private TextField searchCatalogField;
    @FXML
    private VBox memberCatalogListContainer;

    @FXML
    private TextField searchVoucherField;
    @FXML
    private ScrollPane voucherScrollPane;
    @FXML
    private VBox voucherListContainer;
    @FXML
    private Label statusVoucherLabel;

    private final VoucherDAO voucherDAO = new VoucherDAO();
    private final PersonDAO personDAO = new PersonDAO();
    private final MenuDAO menuDAO = new MenuDAO();
    private final Random random = new Random();

    private final ObservableList<Menu> menuTersediaList = FXCollections.observableArrayList();
    private final List<Menu> allMenusCache = new ArrayList<>();
    private final List<VoucherRowItem> voucherRowItems = new ArrayList<>();
    private final List<HistoryRowItem> historyRowItems = new ArrayList<>();
    private final List<CatalogRowItem> catalogRowItems = new ArrayList<>();

    private String currentViewMode = "TUKAR_POIN";

    private static class VoucherRowItem {
        String originalKode;
        String originalMenuId;
        boolean currentStatus;
        Pelanggan originalPelanggan;
        GridPane container;
        TextField kodeField;
        ComboBox<Menu> menuBox;
    }

    private static class HistoryRowItem {
        String searchKey;
        GridPane container;
    }

    private static class CatalogRowItem {
        String searchKey;
        GridPane container;
    }

    @FXML
    public void initialize() {
        voucherDAO.ensureOwnerColumn();
        setupMemberMenuComboFormat(memberMenuComboBox);

        if (memberMenuComboBox != null) {
            memberMenuComboBox.valueProperty().addListener((obs, oldVal, newVal) -> updateSimulasiMember(newVal));
        }

        addSearchListener(searchVoucherField, this::filterVoucherRows);
        addSearchListener(searchHistoryField, this::filterHistoryRows);
        addSearchListener(searchCatalogField, this::filterCatalogRows);

        boolean isPengelola = "PENGELOLA".equals(LoginController.activeRole);
        setViewMode(isPengelola ? "PENGELOLA" : "TUKAR_POIN");
    }

    public void setViewMode(String mode) {
        this.currentViewMode = mode;
        setPaneVisible(memberVoucherPane, "TUKAR_POIN".equals(mode));
        setPaneVisible(memberHistoryPane, "RIWAYAT_VOUCHER".equals(mode));
        setPaneVisible(memberCatalogPane, "DAFTAR_MENU".equals(mode));
        setPaneVisible(pengelolaVoucherPane, "PENGELOLA".equals(mode));
        refreshData();
    }

    @Override
    protected Scene getActiveScene() {
        if (memberVoucherPane != null && memberVoucherPane.getScene() != null) {
            return memberVoucherPane.getScene();
        }
        if (memberHistoryPane != null && memberHistoryPane.getScene() != null) {
            return memberHistoryPane.getScene();
        }
        if (memberCatalogPane != null && memberCatalogPane.getScene() != null) {
            return memberCatalogPane.getScene();
        }
        if (pengelolaVoucherPane != null && pengelolaVoucherPane.getScene() != null) {
            return pengelolaVoucherPane.getScene();
        }
        return null;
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

    private void setupMemberMenuComboFormat(ComboBox<Menu> combo) {
        if (combo == null) {
            return;
        }
        combo.setCellFactory(param -> new ListCell<Menu>() {
            @Override
            protected void updateItem(Menu item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    int poinHarga = Math.round(item.getHarga());
                    setText(item.getNama() + " — " + UiHelper.formatNumber(poinHarga) + " Poin ("
                            + UiHelper.formatRupiah(poinHarga) + ")");
                }
            }
        });
        combo.setButtonCell(new ListCell<Menu>() {
            @Override
            protected void updateItem(Menu item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText("-- Pilih Menu untuk Ditukar --");
                } else {
                    int poinHarga = Math.round(item.getHarga());
                    setText(item.getNama() + " (" + UiHelper.formatNumber(poinHarga) + " Poin)");
                }
            }
        });
    }

    private void setupPengelolaMenuComboFormat(ComboBox<Menu> combo) {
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

    private void updateSimulasiMember(Menu selectedMenu) {
        if (selectedMenu == null) {
            if (memberPoinButuhField != null) {
                memberPoinButuhField.clear();
            }
            if (lblSimulasiPoin != null) {
                lblSimulasiPoin.setStyle("-fx-font-weight: bold; -fx-text-fill: #64748b;");
                lblSimulasiPoin.setText("Silakan pilih menu terlebih dahulu.");
            }
            return;
        }

        int poinButuh = Math.round(selectedMenu.getHarga());
        if (memberPoinButuhField != null) {
            memberPoinButuhField.setText(UiHelper.formatNumber(poinButuh) + " Poin (Setara "
                    + UiHelper.formatRupiah(poinButuh) + ")");
        }

        Pelanggan currentMember = LoginController.activeMember;
        int poinDimiliki = currentMember != null ? currentMember.getPoin() : 0;

        if (lblSimulasiPoin != null) {
            if (poinDimiliki >= poinButuh) {
                int sisa = poinDimiliki - poinButuh;
                lblSimulasiPoin.setStyle("-fx-font-weight: bold; -fx-text-fill: #16a34a;");
                lblSimulasiPoin.setText("Poin mencukupi! Estimasi sisa poin Anda setelah ditukar: "
                        + UiHelper.formatNumber(sisa) + " Poin");
            } else {
                int kurang = poinButuh - poinDimiliki;
                lblSimulasiPoin.setStyle("-fx-font-weight: bold; -fx-text-fill: #dc2626;");
                lblSimulasiPoin.setText("Poin belum cukup (Kurang " + UiHelper.formatNumber(kurang) + " Poin lagi).");
            }
        }
    }

    @FXML
    @Override
    public void refreshData() {
        setStatusText(statusVoucherLabel, "");
        try {
            List<Menu> allMenus = menuDAO.getAllMenu();
            allMenusCache.clear();
            allMenusCache.addAll(allMenus);

            menuTersediaList.clear();
            for (Menu m : allMenus) {
                if (m.getStatus()) {
                    menuTersediaList.add(m);
                }
            }

            if (memberMenuComboBox != null) {
                memberMenuComboBox.setItems(menuTersediaList);
            }

            if ("PENGELOLA".equals(currentViewMode)) {
                refreshPengelolaVoucherList();
            } else if ("RIWAYAT_VOUCHER".equals(currentViewMode)) {
                refreshMemberHistoryList();
            } else if ("DAFTAR_MENU".equals(currentViewMode)) {
                refreshMemberCatalogList();
            } else if (LoginController.activeMember != null) {
                Pelanggan freshMember = personDAO.cariMember(LoginController.activeMember.getIdPelanggan());
                if (freshMember != null) {
                    LoginController.activeMember = freshMember;
                }

                Pelanggan m = LoginController.activeMember;
                if (lblMemberIdentity != null) {
                    lblMemberIdentity.setText(m.getIdPelanggan() + " - " + m.getNama());
                }
                if (lblMemberPoinAktif != null) {
                    lblMemberPoinAktif.setText(UiHelper.formatNumber(m.getPoin()) + " Poin");
                }
                if (lblMemberAkumulasi != null) {
                    lblMemberAkumulasi.setText(UiHelper.formatNumber(m.getAkumulasiPoin()) + " Poin");
                }
                updateSimulasiMember(memberMenuComboBox != null ? memberMenuComboBox.getValue() : null);
            }
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    private void refreshMemberHistoryList() throws SQLException {
        if (memberHistoryListContainer == null) {
            return;
        }
        memberHistoryListContainer.getChildren().clear();
        historyRowItems.clear();

        Pelanggan active = LoginController.activeMember;
        if (active == null) {
            return;
        }

        String myId = safeTrim(active.getIdPelanggan()).toUpperCase();
        for (Voucher v : voucherDAO.getAllVouchers()) {
            String kode = safeTrim(v.getKodeVoucher()).toUpperCase();
            String ownerId = safeTrim(v.getIdPelanggan()).toUpperCase();
            if (!kode.isEmpty() && myId.equals(ownerId)) {
                historyRowItems.add(createMemberHistoryRow(v));
            }
        }

        filterHistoryRows(searchHistoryField != null ? searchHistoryField.getText() : "");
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
            Label emptyLbl = new Label("Belum ada riwayat penukaran voucher untuk akun Anda.");
            emptyLbl.setStyle("-fx-text-fill: #64748b; -fx-font-size: 13px; -fx-padding: 20;");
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
        statusField.setStyle(isUsed
                ? "-fx-background-color: #fee2e2; -fx-text-fill: #dc2626; -fx-font-weight: bold; -fx-background-radius: 6px; -fx-border-color: #fecaca; -fx-border-radius: 6px;"
                : "-fx-background-color: #dcfce7; -fx-text-fill: #16a34a; -fx-font-weight: bold; -fx-background-radius: 6px; -fx-border-color: #bbf7d0; -fx-border-radius: 6px;");

        Button barcodeBtn = new Button("Lihat Barcode");
        barcodeBtn.getStyleClass().add("add-paket-item-btn");
        barcodeBtn.setMaxWidth(Double.MAX_VALUE);
        barcodeBtn.setOnAction(e -> tampilkanPopupBarcode(voucher, hadiah));

        grid.add(kodeField, 0, 0);
        grid.add(menuField, 1, 0);
        grid.add(poinField, 2, 0);
        grid.add(statusField, 3, 0);
        grid.add(barcodeBtn, 4, 0);

        item.container = grid;
        return item;
    }

    private void refreshMemberCatalogList() {
        if (memberCatalogListContainer == null) {
            return;
        }
        memberCatalogListContainer.getChildren().clear();
        catalogRowItems.clear();

        Map<String, String> satuanNameMap = new HashMap<>();
        for (Menu m : allMenusCache) {
            satuanNameMap.put(m.getId().trim().toUpperCase(), m.getNama());
        }

        for (Menu m : allMenusCache) {
            catalogRowItems.add(createCatalogRow(m, satuanNameMap));
        }

        filterCatalogRows(searchCatalogField != null ? searchCatalogField.getText() : "");
    }

    private void filterCatalogRows(String keyword) {
        if (memberCatalogListContainer == null) {
            return;
        }
        String lower = safeLower(keyword);
        memberCatalogListContainer.getChildren().clear();

        for (CatalogRowItem row : catalogRowItems) {
            if (lower.isEmpty() || row.searchKey.contains(lower)) {
                memberCatalogListContainer.getChildren().add(row.container);
            }
        }
    }

    private CatalogRowItem createCatalogRow(Menu menu, Map<String, String> satuanNameMap) {
        CatalogRowItem item = new CatalogRowItem();
        String tipe = menu.getTipeMenu();
        String nama = menu.getNama() != null ? menu.getNama() : "-";
        String hargaText = UiHelper.formatRupiah(menu.getHarga());
        String deskripsi = menu.getDeskripsi() != null ? menu.getDeskripsi() : "-";

        String infoSpesifik;
        if (menu instanceof MenuPaket) {
            String rawDaftar = ((MenuPaket) menu).getDaftarMenu();
            StringBuilder sb = new StringBuilder();
            if (rawDaftar != null && !rawDaftar.trim().isEmpty()) {
                for (String code : rawDaftar.split("[;,]")) {
                    String trimmed = code.trim().toUpperCase();
                    if (!trimmed.isEmpty()) {
                        if (sb.length() > 0) {
                            sb.append("\n");
                        }
                        String mName = satuanNameMap.getOrDefault(trimmed, trimmed);
                        sb.append("• ").append(mName);
                    }
                }
            }
            infoSpesifik = sb.length() > 0 ? sb.toString() : "-";
        } else if (menu instanceof MenuSatuan) {
            infoSpesifik = ((MenuSatuan) menu).getKategori();
        } else {
            infoSpesifik = "-";
        }

        boolean tersedia = menu.getStatus();
        item.searchKey = (tipe + " " + nama + " " + deskripsi + " " + infoSpesifik).toLowerCase();

        GridPane grid = createRowCardGrid(
                fixedColumn(85.0, HPos.CENTER),
                growingColumn(150.0, 185.0),
                fixedColumn(120.0, HPos.CENTER),
                growingColumn(160.0, 200.0),
                growingColumn(200.0, 250.0),
                fixedColumn(95.0, HPos.CENTER));

        Label tipeLabel = UiHelper.createReadOnlyLabel(tipe, true);
        Label namaLabel = UiHelper.createReadOnlyLabel(nama, false);
        Label hargaLabel = UiHelper.createReadOnlyLabel(hargaText, true);
        Label deskripsiLabel = UiHelper.createReadOnlyLabel(deskripsi, false);
        Label spesifikLabel = UiHelper.createReadOnlyLabel(infoSpesifik, false);
        Label statusLabel = UiHelper.createReadOnlyLabel(tersedia ? "Tersedia" : "Habis", true);

        statusLabel.setStyle(tersedia
                ? "-fx-background-color: #dcfce7; -fx-text-fill: #16a34a; -fx-font-weight: bold; -fx-background-radius: 6px; -fx-border-color: #bbf7d0; -fx-border-radius: 6px; -fx-padding: 6 10 6 10;"
                : "-fx-background-color: #fee2e2; -fx-text-fill: #dc2626; -fx-font-weight: bold; -fx-background-radius: 6px; -fx-border-color: #fecaca; -fx-border-radius: 6px; -fx-padding: 6 10 6 10;");

        centerVertically(tipeLabel, namaLabel, hargaLabel, deskripsiLabel, spesifikLabel, statusLabel);

        grid.add(tipeLabel, 0, 0);
        grid.add(namaLabel, 1, 0);
        grid.add(hargaLabel, 2, 0);
        grid.add(deskripsiLabel, 3, 0);
        grid.add(spesifikLabel, 4, 0);
        grid.add(statusLabel, 5, 0);

        item.container = grid;
        return item;
    }

    private void refreshPengelolaVoucherList() throws SQLException {
        if (voucherListContainer == null) {
            return;
        }
        voucherListContainer.getChildren().clear();
        voucherRowItems.clear();

        for (Voucher v : voucherDAO.getAllVouchers()) {
            voucherRowItems.add(createVoucherRow(v));
        }

        filterVoucherRows(searchVoucherField != null ? searchVoucherField.getText() : "");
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
        statusField.setStyle(sudahDipakai
                ? "-fx-background-color: #dcfce7; -fx-text-fill: #16a34a; -fx-font-weight: bold; -fx-border-color: #bbf7d0; -fx-border-radius: 6px; -fx-background-radius: 6px;"
                : "-fx-background-color: #fee2e2; -fx-text-fill: #dc2626; -fx-font-weight: bold; -fx-border-color: #fecaca; -fx-border-radius: 6px; -fx-background-radius: 6px;");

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
            kodeField.setText(generateKodeVoucher("NEW"));
            menuBox.setValue(null);
        }

        menuBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && item.originalKode == null) {
                kodeField.setText(generateKodeVoucher(newVal.getId()));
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
            tampilkanPopupBarcode(tempVoucher, selectedMenu);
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
                setStatusText(statusVoucherLabel, "Voucher " + item.originalKode + " berhasil dihapus.");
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
            for (VoucherRowItem row : voucherRowItems) {
                String kode = row.kodeField.getText().trim();
                Menu selectedMenu = row.menuBox.getValue();

                if (row.originalKode == null || row.originalKode.isEmpty()) {
                    voucherDAO.saveVoucher(new Voucher(kode, selectedMenu, false));
                    row.originalKode = kode;
                    row.originalMenuId = selectedMenu.getId();
                } else if (row.originalMenuId == null
                        || !row.originalMenuId.equalsIgnoreCase(selectedMenu.getId())) {
                    voucherDAO.updateVoucherMenu(row.originalKode, selectedMenu.getId());
                    row.originalKode = kode;
                    row.originalMenuId = selectedMenu.getId();
                }
            }

            refreshData();
            setStatusText(statusVoucherLabel, "Semua perubahan voucher berhasil disimpan!");
        } catch (SQLException e) {
            showAlert("Gagal Menyimpan Voucher", e.getMessage());
        }
    }

    @FXML
    private void handleTukarPoinMember() {
        Pelanggan member = LoginController.activeMember;
        Menu menu = memberMenuComboBox.getValue();

        if (member == null) {
            showAlert("Peringatan", "Sesi member tidak ditemukan. Silakan login ulang.");
            return;
        }
        if (menu == null) {
            showAlert("Peringatan", "Silakan pilih menu yang ingin ditukar terlebih dahulu!");
            return;
        }

        int poinButuh = Math.round(menu.getHarga());
        if (member.getPoin() < poinButuh) {
            showAlert(
                    "Poin Tidak Cukup",
                    "Poin aktif Anda (" + UiHelper.formatNumber(member.getPoin())
                            + " Poin) belum mencukupi untuk menukar "
                            + menu.getNama() + " (" + UiHelper.formatNumber(poinButuh) + " Poin).");
            return;
        }

        String kode = generateKodeVoucher(menu.getId());
        try {
            Voucher v = new Voucher(kode, menu, false, member);
            voucherDAO.tukarPoinKeVoucher(member, poinButuh, v);

            memberMenuComboBox.setValue(null);
            refreshData();
            tampilkanPopupBarcode(v, menu);
        } catch (SQLException e) {
            showAlert("Gagal Menukar Poin", e.getMessage());
        }
    }

    private String generateKodeVoucher(String menuId) {
        int random4Digit = 1000 + random.nextInt(9000);
        return ("VCR-" + menuId + "-" + random4Digit).toUpperCase();
    }

    private void tampilkanPopupBarcode(Voucher voucher, Menu menuFallback) {
        Stage popupStage = UiHelper.createTransparentModalStage(getActiveWindow(),
                "Barcode Voucher - " + voucher.getKodeVoucher());

        String kode = voucher.getKodeVoucher().toUpperCase();
        Menu menuObj = menuFallback != null ? menuFallback : voucher.getMenu();
        String namaMenu = menuObj != null && menuObj.getNama() != null ? menuObj.getNama() : "-";
        Canvas barcodeCanvas = Code39BarcodeUtil.createBarcodeCanvas(kode, namaMenu);

        SVGPath barcodeSvg = new SVGPath();
        barcodeSvg.setContent(UiHelper.BARCODE_ICON_PATH);
        barcodeSvg.setFill(Color.web("#DF0001"));
        barcodeSvg.setScaleX(1.15);
        barcodeSvg.setScaleY(1.15);

        StackPane iconCircle = new StackPane(barcodeSvg);
        iconCircle.setPrefSize(48.0, 48.0);
        iconCircle.setMaxSize(48.0, 48.0);
        iconCircle.setStyle(
                "-fx-background-color: #fee2e2; -fx-border-color: #fecaca; "
                        + "-fx-border-width: 1.5px; -fx-background-radius: 24px; -fx-border-radius: 24px;");

        Label titleLbl = new Label("BARCODE VOUCHER MENU");
        titleLbl.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        Label subLbl = new Label("Tunjukkan barcode atau kode voucher di bawah ini kepada Kasir:");
        subLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #64748b;");

        TextField codeDisplayField = new TextField(kode);
        codeDisplayField.setEditable(false);
        codeDisplayField.setFocusTraversable(false);
        codeDisplayField.setAlignment(Pos.CENTER);
        codeDisplayField.setPrefWidth(230.0);
        codeDisplayField.setPrefHeight(36.0);
        codeDisplayField.setStyle(
                "-fx-font-family: 'Consolas', monospace; -fx-font-size: 16px; -fx-font-weight: bold; "
                        + "-fx-text-fill: #0f172a; -fx-background-color: #f1f5f9; -fx-border-color: #cbd5e1; "
                        + "-fx-border-radius: 8px; -fx-background-radius: 8px;");

        Label feedbackLabel = new Label("");
        feedbackLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");

        Button btnCopy = new Button("Salin Kode");
        btnCopy.setPrefHeight(36.0);
        String copyNormalStyle = "-fx-background-color: #1e293b; -fx-text-fill: white; -fx-font-weight: bold; "
                + "-fx-padding: 8 14 8 14; -fx-background-radius: 8px; -fx-cursor: hand;";
        String copyHoverStyle = "-fx-background-color: #0f172a; -fx-text-fill: white; -fx-font-weight: bold; "
                + "-fx-padding: 8 14 8 14; -fx-background-radius: 8px; -fx-cursor: hand;";
        btnCopy.setStyle(copyNormalStyle);
        btnCopy.setOnMouseEntered(e -> btnCopy.setStyle(copyHoverStyle));
        btnCopy.setOnMouseExited(e -> btnCopy.setStyle(copyNormalStyle));
        btnCopy.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(kode);
            Clipboard.getSystemClipboard().setContent(content);
            feedbackLabel.setText("✔ Kode voucher berhasil disalin ke clipboard!");
        });

        HBox copyBox = new HBox(8.0, codeDisplayField, btnCopy);
        copyBox.setAlignment(Pos.CENTER);

        Button btnSaveDevice = new Button("Simpan Barcode ke Device (.PNG)");
        btnSaveDevice.setPrefHeight(38.0);
        String saveNormalStyle = "-fx-background-color: #16a34a; -fx-text-fill: white; -fx-font-weight: bold; "
                + "-fx-padding: 9 18 9 18; -fx-background-radius: 8px; -fx-cursor: hand;";
        String saveHoverStyle = "-fx-background-color: #15803d; -fx-text-fill: white; -fx-font-weight: bold; "
                + "-fx-padding: 9 18 9 18; -fx-background-radius: 8px; -fx-cursor: hand;";
        btnSaveDevice.setStyle(saveNormalStyle);
        btnSaveDevice.setOnMouseEntered(e -> btnSaveDevice.setStyle(saveHoverStyle));
        btnSaveDevice.setOnMouseExited(e -> btnSaveDevice.setStyle(saveNormalStyle));
        btnSaveDevice.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Simpan Barcode Voucher");
            fileChooser.setInitialFileName("Barcode-" + kode + ".png");
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG Image (*.png)", "*.png"));

            File file = fileChooser.showSaveDialog(popupStage);
            if (file != null) {
                try {
                    Code39BarcodeUtil.saveCanvasToPng(barcodeCanvas, file);
                    feedbackLabel.setText("✔ Barcode berhasil disimpan ke: " + file.getName());
                } catch (Exception ex) {
                    UiHelper.showWarningAlert(popupStage, "Gagal Menyimpan Gambar", ex.getMessage());
                }
            }
        });

        Button btnClose = new Button("Tutup");
        btnClose.setPrefHeight(38.0);
        String closeNormalStyle = "-fx-background-color: #f1f5f9; -fx-text-fill: #334155; -fx-border-color: #cbd5e1; "
                + "-fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-weight: bold; "
                + "-fx-padding: 9 18 9 18; -fx-cursor: hand;";
        String closeHoverStyle = "-fx-background-color: #e2e8f0; -fx-text-fill: #0f172a; -fx-border-color: #94a3b8; "
                + "-fx-border-radius: 8px; -fx-background-radius: 8px; -fx-font-weight: bold; "
                + "-fx-padding: 9 18 9 18; -fx-cursor: hand;";
        btnClose.setStyle(closeNormalStyle);
        btnClose.setOnMouseEntered(e -> btnClose.setStyle(closeHoverStyle));
        btnClose.setOnMouseExited(e -> btnClose.setStyle(closeNormalStyle));
        btnClose.setOnAction(e -> popupStage.close());

        HBox actionBox = new HBox(10.0, btnSaveDevice, btnClose);
        actionBox.setAlignment(Pos.CENTER);

        VBox cardBox = new VBox(8.0, barcodeCanvas);
        cardBox.setAlignment(Pos.CENTER);
        cardBox.setStyle(
                "-fx-background-color: white; -fx-border-color: #cbd5e1; -fx-border-radius: 10px; -fx-background-radius: 10px; -fx-padding: 12;");

        VBox root = new VBox(12.0, iconCircle, titleLbl, subLbl, cardBox, copyBox, feedbackLabel, actionBox);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(22.0, 26.0, 22.0, 26.0));
        root.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #cbd5e1; -fx-border-width: 1.5px; "
                        + "-fx-background-radius: 16px; -fx-border-radius: 16px; "
                        + "-fx-effect: dropshadow(three-pass-box, rgba(15, 23, 42, 0.22), 24, 0, 0, 8);");

        popupStage.setScene(UiHelper.createTransparentDialogScene(root, popupStage, null, popupStage::close, null));
        popupStage.setResizable(false);
        popupStage.showAndWait();
    }
}