package main.java.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;
import main.java.database.MenuDAO;
import main.java.database.PersonDAO;
import main.java.database.StrukDAO;
import main.java.database.VoucherDAO;
import main.java.model.ItemPesanan;
import main.java.model.Kasir;
import main.java.model.Menu;
import main.java.model.MenuSatuan;
import main.java.model.Pelanggan;
import main.java.model.Struk;
import main.java.model.Voucher;
import main.java.util.ReceiptPrinterService;
import main.java.util.UiHelper;
import main.java.util.VoiceAnnouncementService;
import main.java.util.WebcamScannerService;
import main.java.view.CustomerDisplayWindow;

public class StrukTableController extends BaseTableController {

    private static final String[] MEMBER_INFO_CLASSES = {
            "badge-neutral", "badge-info", "badge-success", "badge-danger"
    };

    private static final String[] STATUS_BADGE_CLASSES = {
            "menu-id-readonly", "badge-success", "badge-danger"
    };

    private static final String[] DISPLAY_TOGGLE_CLASSES = {
            "btn-display-on", "btn-display-off"
    };

    @FXML
    private VBox transaksiPane;
    @FXML
    private VBox riwayatPane;
    @FXML
    private Button btnToggleCustomerDisplay;

    @FXML
    private RadioButton dineInRadio;
    @FXML
    private RadioButton takeawayRadio;
    @FXML
    private CheckBox isMemberCheckBox;
    @FXML
    private TextField idMemberField;
    @FXML
    private Button cariMemberBtn;
    @FXML
    private TextField namaPelangganField;
    @FXML
    private TextField noMejaField;
    @FXML
    private Label lblInfoMember;

    @FXML
    private TextField filterMenuField;
    @FXML
    private ComboBox<Menu> menuComboBox;
    @FXML
    private HBox qtyStepperContainer;
    @FXML
    private TextField kodeVoucherField;

    @FXML
    private VBox keranjangListContainer;
    @FXML
    private Label lblJumlahItemKeranjang;
    @FXML
    private Label lblTotalHarga;

    @FXML
    private TextField searchRiwayatField;
    @FXML
    private VBox riwayatListContainer;

    private TextField jumlahField;

    private final MenuDAO menuDAO = new MenuDAO();
    private final PersonDAO personDAO = new PersonDAO();
    private final VoucherDAO voucherDAO = new VoucherDAO();
    private final StrukDAO strukDAO = new StrukDAO();

    private final ObservableList<Menu> allAvailableMenus = FXCollections.observableArrayList();
    private final List<CartEntry> keranjangEntries = new ArrayList<>();
    private final List<String> voucherDiklaimList = new ArrayList<>();
    private final List<RiwayatRowItem> riwayatRowItems = new ArrayList<>();

    private Pelanggan activeMember = null;
    private String currentViewMode = "TRANSAKSI";

    private static class CartEntry {
        Menu menu;
        int qty;
        boolean isVoucher;
        String kodeVoucher;
    }

    private static class RiwayatRowItem {
        String kasirName;
        double totalHarga;
        String searchKey;
        GridPane container;
    }

    @FXML
    public void initialize() {
        strukDAO.ensureSudahDiambilColumn();
        UiHelper.applyNumericOnlyFilter(noMejaField, 2);
        setupMemberIdPrefixFormatter();
        setupQtyInputStepper();
        setupMenuComboBox();

        if (btnToggleCustomerDisplay != null) {
            CustomerDisplayWindow.addStateListener(this::updateCustomerDisplayToggleButton);
        }

        ToggleGroup typeGroup = new ToggleGroup();
        if (dineInRadio != null && takeawayRadio != null) {
            dineInRadio.setToggleGroup(typeGroup);
            takeawayRadio.setToggleGroup(typeGroup);
            dineInRadio.setSelected(false);
            takeawayRadio.setSelected(false);

            if (noMejaField != null) {
                noMejaField.setDisable(true);
                noMejaField.setPromptText("Pilih Dine In / Takeaway");
            }

            typeGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
                if (noMejaField == null) {
                    return;
                }
                if (newVal == null) {
                    noMejaField.setDisable(true);
                    noMejaField.clear();
                    noMejaField.setPromptText("Pilih Dine In / Takeaway");
                } else if (takeawayRadio.isSelected()) {
                    noMejaField.setDisable(true);
                    noMejaField.clear();
                    noMejaField.setPromptText("Takeaway");
                } else {
                    noMejaField.setDisable(false);
                    noMejaField.setPromptText("Masukkan angka 1-99");
                }
            });
        }

        addSearchListener(filterMenuField, this::filterMenuCombo);

        if (kodeVoucherField != null) {
            kodeVoucherField.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER) {
                    handleKlaimVoucher();
                }
            });
        }

        addSearchListener(searchRiwayatField, this::filterRiwayatRows);

        if (namaPelangganField != null) {
            namaPelangganField.textProperty().addListener((obs, oldVal, newVal) -> {
                if ("KASIR".equalsIgnoreCase(LoginController.activeRole)
                        && "TRANSAKSI".equalsIgnoreCase(currentViewMode)
                        && transaksiPane != null && transaksiPane.getScene() != null) {
                    CustomerDisplayWindow.updateCustomerName(newVal);
                }
            });
        }

        setViewMode("TRANSAKSI");
    }

    @FXML
    private void handleToggleCustomerDisplay() {
        if (CustomerDisplayWindow.isOpen()) {
            CustomerDisplayWindow.close();
        } else {
            CustomerDisplayWindow.open();
            syncCustomerDisplayCurrentState();
        }
        updateCustomerDisplayToggleButton(CustomerDisplayWindow.isOpen());
    }

    private void updateCustomerDisplayToggleButton(boolean isOpen) {
        if (btnToggleCustomerDisplay == null) {
            return;
        }
        btnToggleCustomerDisplay.setText(isOpen ? "Layar Pelanggan: ON" : "Layar Pelanggan: OFF");
        btnToggleCustomerDisplay.setGraphic(UiHelper.createSvgIcon(
                isOpen ? UiHelper.MONITOR_ICON_PATH : UiHelper.MONITOR_OFF_ICON_PATH,
                0.65,
                "display-toggle-icon"));
        btnToggleCustomerDisplay.setGraphicTextGap(6.0);
        UiHelper.setSingleStyleClass(
                btnToggleCustomerDisplay,
                isOpen ? "btn-display-on" : "btn-display-off",
                DISPLAY_TOGGLE_CLASSES);
    }

    private void syncCustomerDisplayCurrentState() {
        int totalItems = 0;
        double totalHarga = 0;
        for (CartEntry entry : keranjangEntries) {
            totalItems += entry.qty;
            if (!entry.isVoucher) {
                totalHarga += entry.menu.getHarga() * entry.qty;
            }
        }
        syncCustomerDisplay(totalItems, totalHarga);
    }

    private void syncCustomerDisplay(int totalItems, double totalHarga) {
        if (!CustomerDisplayWindow.isOpen()) {
            return;
        }
        List<CustomerDisplayWindow.DisplayCartItem> displayItems = new ArrayList<>();
        for (CartEntry entry : keranjangEntries) {
            String displayNama = entry.isVoucher
                    ? entry.menu.getNama() + " (Voucher: " + entry.kodeVoucher + ")"
                    : entry.menu.getNama();
            double hargaSatuan = entry.isVoucher ? 0 : entry.menu.getHarga();
            double subtotal = hargaSatuan * entry.qty;
            displayItems.add(new CustomerDisplayWindow.DisplayCartItem(
                    displayNama, hargaSatuan, entry.qty, subtotal, entry.isVoucher));
        }
        CustomerDisplayWindow.updateCart(displayItems, totalItems, totalHarga);
        CustomerDisplayWindow.updateCustomerName(namaPelangganField != null ? namaPelangganField.getText() : "");
    }

    private boolean isPengelolaMode() {
        return "KELOLA_TRANSAKSI".equalsIgnoreCase(currentViewMode)
                || "PENGELOLA".equalsIgnoreCase(LoginController.activeRole);
    }

    private boolean isMemberMode() {
        return "RIWAYAT_MEMBER".equalsIgnoreCase(currentViewMode)
                || "MEMBER".equalsIgnoreCase(LoginController.activeRole);
    }

    public void setViewMode(String mode) {
        this.currentViewMode = mode;
        boolean isRiwayat = "RIWAYAT".equalsIgnoreCase(mode)
                || "RIWAYAT_MEMBER".equalsIgnoreCase(mode)
                || "KELOLA_TRANSAKSI".equalsIgnoreCase(mode);

        if ("RIWAYAT".equalsIgnoreCase(mode)) {
            VoiceAnnouncementService.warmUp();
        }

        setPaneVisible(transaksiPane, !isRiwayat);
        setPaneVisible(riwayatPane, isRiwayat);

        if (!isRiwayat) {
            updateCustomerDisplayToggleButton(CustomerDisplayWindow.isOpen());
        }

        updateRiwayatHeaderLabels();
        syncRiwayatHeaderGrid();
        refreshData();
    }

    @Override
    protected Scene getActiveScene() {
        if (lblTotalHarga != null && lblTotalHarga.getScene() != null) {
            return lblTotalHarga.getScene();
        }
        if (transaksiPane != null && transaksiPane.getScene() != null) {
            return transaksiPane.getScene();
        }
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

    private void updateRiwayatHeaderLabels() {
        if (riwayatPane == null || riwayatPane.getChildren().isEmpty()) {
            return;
        }
        Node firstChild = riwayatPane.getChildren().get(0);
        if (firstChild instanceof HBox) {
            HBox topBar = (HBox) firstChild;
            if (!topBar.getChildren().isEmpty() && topBar.getChildren().get(0) instanceof VBox) {
                VBox titleBox = (VBox) topBar.getChildren().get(0);
                if (titleBox.getChildren().size() >= 2) {
                    Label titleLbl = (titleBox.getChildren().get(0) instanceof Label)
                            ? (Label) titleBox.getChildren().get(0)
                            : null;
                    Label subLbl = (titleBox.getChildren().get(1) instanceof Label)
                            ? (Label) titleBox.getChildren().get(1)
                            : null;

                    if (isPengelolaMode()) {
                        if (titleLbl != null) {
                            titleLbl.setText("KELOLA TRANSAKSI KASIR");
                        }
                        if (subLbl != null) {
                            subLbl.setText("Daftar seluruh transaksi dari masing-masing kasir");
                        }
                    } else if (isMemberMode()) {
                        if (titleLbl != null) {
                            titleLbl.setText("RIWAYAT PESANAN SAYA");
                        }
                        if (subLbl != null) {
                            subLbl.setText("Daftar seluruh riwayat pesanan Anda sebagai member");
                        }
                    } else {
                        if (titleLbl != null) {
                            titleLbl.setText("RIWAYAT TRANSAKSI");
                        }
                        if (subLbl != null) {
                            subLbl.setText("Daftar transaksi yang Anda layani");
                        }
                    }
                }
            }
        }
    }

    private void syncRiwayatHeaderGrid() {
        if (riwayatPane == null || riwayatPane.getChildren().size() < 2) {
            return;
        }
        Node secondChild = riwayatPane.getChildren().get(1);
        if (!(secondChild instanceof GridPane)) {
            return;
        }

        GridPane headerGrid = (GridPane) secondChild;
        headerGrid.getColumnConstraints().clear();
        headerGrid.getChildren().clear();

        if (isMemberMode()) {
            headerGrid.getColumnConstraints().addAll(
                    rangedColumn(155.0, 165.0, 175.0, null),
                    rangedColumn(130.0, 140.0, 150.0, HPos.CENTER),
                    rangedColumn(135.0, 155.0, 180.0, null),
                    rangedColumn(110.0, 120.0, 130.0, HPos.CENTER),
                    growingColumn(180.0, 230.0),
                    fixedColumn(120.0, HPos.CENTER),
                    fixedColumn(125.0, HPos.CENTER));
            addHeaderLabels(headerGrid, "ID Transaksi", "Waktu", "Pelanggan & Meja",
                    "Total Bayar", "Rincian Pesanan", "Detail Struk", "Status Pesanan");
        } else if (isPengelolaMode()) {
            headerGrid.getColumnConstraints().addAll(
                    rangedColumn(145.0, 155.0, 165.0, null),
                    rangedColumn(125.0, 135.0, 145.0, HPos.CENTER),
                    rangedColumn(70.0, 80.0, 90.0, HPos.CENTER),
                    rangedColumn(130.0, 150.0, 175.0, null),
                    rangedColumn(105.0, 115.0, 125.0, HPos.CENTER),
                    growingColumn(160.0, 210.0),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(55.0, HPos.CENTER));
            addHeaderLabels(headerGrid, "ID Transaksi", "Waktu", "Kasir", "Pelanggan & Meja",
                    "Total Bayar", "Rincian Pesanan", "Detail Struk", "Status", "Hapus");
        } else {
            headerGrid.getColumnConstraints().addAll(
                    rangedColumn(145.0, 155.0, 165.0, null),
                    rangedColumn(125.0, 135.0, 145.0, HPos.CENTER),
                    rangedColumn(70.0, 80.0, 90.0, HPos.CENTER),
                    rangedColumn(130.0, 150.0, 175.0, null),
                    rangedColumn(105.0, 115.0, 125.0, HPos.CENTER),
                    growingColumn(160.0, 210.0),
                    fixedColumn(115.0, HPos.CENTER),
                    fixedColumn(120.0, HPos.CENTER),
                    fixedColumn(70.0, HPos.CENTER));
            addHeaderLabels(headerGrid, "ID Transaksi", "Waktu", "Kasir", "Pelanggan & Meja",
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

    private ItemPesanan buildItemPesanan(CartEntry entry) {
        Menu menuArg = entry.isVoucher
                ? new MenuSatuan(
                        entry.menu.getId(),
                        entry.menu.getNama() + " (Voucher)",
                        0.0f,
                        entry.menu.getDeskripsi(),
                        "Voucher",
                        true)
                : entry.menu;
        return new ItemPesanan(menuArg, entry.qty);
    }

    private void setupMemberIdPrefixFormatter() {
        if (idMemberField == null) {
            return;
        }
        UiHelper.applyMemberIdPrefixFilter(idMemberField,
                () -> isMemberCheckBox != null && isMemberCheckBox.isSelected());
        idMemberField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                handleCariMember();
            }
        });
    }

    private void setupQtyInputStepper() {
        jumlahField = new TextField("1");
        jumlahField.setPrefWidth(55.0);
        jumlahField.setAlignment(Pos.CENTER);
        jumlahField.getStyleClass().add("menu-input");
        UiHelper.applyNumericOnlyFilter(jumlahField, 3);

        HBox stepper = UiHelper.createNumberStepper(jumlahField, 1, 1, false);
        if (qtyStepperContainer != null) {
            qtyStepperContainer.getChildren().setAll(stepper.getChildren());
        }
    }

    private int parseQty(String text) {
        if (text == null || text.trim().isEmpty()) {
            return 1;
        }
        try {
            return Math.max(1, Integer.parseInt(text.trim()));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private void setupMenuComboBox() {
        if (menuComboBox == null) {
            return;
        }
        UiHelper.configureDownwardDropdown(menuComboBox);
        menuComboBox.setCellFactory(param -> new ListCell<Menu>() {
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
        applyMenuComboButtonCell();
    }

    private void applyMenuComboButtonCell() {
        menuComboBox.setButtonCell(new ListCell<Menu>() {
            @Override
            protected void updateItem(Menu item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText("-- Pilih Menu Restoran --");
                } else {
                    setText(item.getNama() + " — " + UiHelper.formatRupiah(item.getHarga()));
                }
            }
        });
    }

    private void filterMenuCombo(String keyword) {
        if (menuComboBox == null) {
            return;
        }
        String lower = safeLower(keyword);
        if (lower.isEmpty()) {
            menuComboBox.setItems(allAvailableMenus);
            return;
        }

        ObservableList<Menu> filtered = FXCollections.observableArrayList();
        for (Menu m : allAvailableMenus) {
            String name = safeLower(m.getNama());
            String id = safeLower(m.getId());
            if (name.contains(lower) || id.contains(lower)) {
                filtered.add(m);
            }
        }
        menuComboBox.setItems(filtered);
        if (!filtered.isEmpty()) {
            menuComboBox.getSelectionModel().selectFirst();
        }
    }

    @FXML
    @Override
    public void refreshData() {
        try {
            List<Menu> allMenus = menuDAO.getAllMenu();
            allAvailableMenus.clear();
            for (Menu m : allMenus) {
                if (m.getStatus()) {
                    allAvailableMenus.add(m);
                }
            }
            filterMenuCombo(filterMenuField != null ? filterMenuField.getText() : "");

            if ("RIWAYAT".equalsIgnoreCase(currentViewMode)
                    || "RIWAYAT_MEMBER".equalsIgnoreCase(currentViewMode)
                    || "KELOLA_TRANSAKSI".equalsIgnoreCase(currentViewMode)) {
                refreshRiwayatList();
            } else {
                renderKeranjangRows();
            }
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    @FXML
    private void handleToggleMember() {
        boolean isMember = isMemberCheckBox.isSelected();
        idMemberField.setDisable(!isMember);
        cariMemberBtn.setDisable(!isMember);
        namaPelangganField.setEditable(!isMember);

        if (isMember) {
            idMemberField.setText(UiHelper.MEMBER_PREFIX);
            namaPelangganField.clear();
            UiHelper.setSingleStyleClass(lblInfoMember, "badge-info", MEMBER_INFO_CLASSES);
            lblInfoMember.setText("Ketik 4 digit ID Member lalu tekan Enter atau klik Cari");
            Platform.runLater(() -> {
                idMemberField.requestFocus();
                idMemberField.positionCaret(idMemberField.getText().length());
            });
        } else {
            activeMember = null;
            idMemberField.clear();
            namaPelangganField.clear();
            UiHelper.setSingleStyleClass(lblInfoMember, "badge-neutral", MEMBER_INFO_CLASSES);
            lblInfoMember.setText("Status: Pelanggan Umum (Non-Member)");
        }
    }

    @FXML
    private void handleCariMember() {
        String idCari = safeTrim(idMemberField.getText());
        if (!idCari.matches("MBR-\\d{4}")) {
            showAlert("Format ID Member", "Masukkan 4 angka ID Member setelah MBR- (contoh: MBR-0001)!");
            return;
        }

        try {
            Pelanggan p = personDAO.cariMember(idCari);
            if (p != null) {
                activeMember = p;
                namaPelangganField.setText(p.getNama());
                UiHelper.setSingleStyleClass(lblInfoMember, "badge-success", MEMBER_INFO_CLASSES);
                lblInfoMember.setText("✔ Member Ditemukan: " + p.getNama() + " | Poin Aktif: "
                        + UiHelper.formatNumber(p.getPoin()) + " Poin");
            } else {
                activeMember = null;
                namaPelangganField.clear();
                UiHelper.setSingleStyleClass(lblInfoMember, "badge-danger", MEMBER_INFO_CLASSES);
                lblInfoMember.setText("✖ Member dengan ID " + idCari + " tidak ditemukan!");
            }
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    @FXML
    private void handleTambahPesanan() {
        Menu selected = menuComboBox.getValue();
        if (selected == null) {
            showAlert("Pilih Menu", "Silakan pilih menu terlebih dahulu!");
            return;
        }

        int qty = parseQty(jumlahField.getText());
        boolean sudahAda = false;

        for (CartEntry entry : keranjangEntries) {
            if (!entry.isVoucher && entry.menu.getId().equalsIgnoreCase(selected.getId())) {
                entry.qty += qty;
                sudahAda = true;
                break;
            }
        }

        if (!sudahAda) {
            CartEntry baru = new CartEntry();
            baru.menu = selected;
            baru.qty = qty;
            baru.isVoucher = false;
            baru.kodeVoucher = null;
            keranjangEntries.add(baru);
        }

        jumlahField.setText("1");
        clearSearchIfPresent(filterMenuField);

        if (menuComboBox != null) {
            menuComboBox.getSelectionModel().clearSelection();
            menuComboBox.setValue(null);
            applyMenuComboButtonCell();
        }

        renderKeranjangRows();
    }

    @FXML
    private void handleKlaimVoucher() {
        String kode = safeTrim(kodeVoucherField.getText()).toUpperCase();
        if (kode.isEmpty()) {
            showAlert("Kode Voucher Kosong", "Masukkan kode voucher atau gunakan tombol Scan Barcode!");
            return;
        }
        klaimVoucherByKode(kode);
    }

    private boolean klaimVoucherByKode(String kode) {
        String cleanKode = kode.trim().toUpperCase();
        if (voucherDiklaimList.contains(cleanKode)) {
            showAlert("Voucher Sudah Diklaim", "Kode voucher " + cleanKode + " sudah ada di dalam keranjang!");
            return false;
        }

        try {
            Voucher v = voucherDAO.findAvailableByKode(cleanKode);
            if (v == null) {
                showAlert("Voucher Tidak Valid",
                        "Voucher " + cleanKode + " tidak ditemukan atau sudah pernah dipakai!");
                return false;
            }

            Menu hadiah = v.getMenu();
            if (hadiah == null) {
                showAlert("Error Voucher", "Menu hadiah untuk voucher ini tidak ditemukan");
                return false;
            }

            CartEntry voucherEntry = new CartEntry();
            voucherEntry.menu = hadiah;
            voucherEntry.qty = 1;
            voucherEntry.isVoucher = true;
            voucherEntry.kodeVoucher = cleanKode;

            keranjangEntries.add(voucherEntry);
            voucherDiklaimList.add(cleanKode);

            if (kodeVoucherField != null) {
                kodeVoucherField.clear();
            }
            renderKeranjangRows();
            return true;
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
            return false;
        }
    }

    private void renderKeranjangRows() {
        if (keranjangListContainer == null) {
            return;
        }
        keranjangListContainer.getChildren().clear();

        if (keranjangEntries.isEmpty()) {
            Label emptyLbl = new Label("Keranjang pesanan masih kosong\nSilakan pilih menu atau scan barcode voucher");
            emptyLbl.getStyleClass().add("empty-state-label");
            keranjangListContainer.getChildren().add(emptyLbl);
        } else {
            for (CartEntry entry : keranjangEntries) {
                keranjangListContainer.getChildren().add(createCartRowNode(entry));
            }
        }

        int totalItems = 0;
        double totalHarga = 0;
        for (CartEntry entry : keranjangEntries) {
            totalItems += entry.qty;
            if (!entry.isVoucher) {
                totalHarga += entry.menu.getHarga() * entry.qty;
            }
        }

        if (lblJumlahItemKeranjang != null) {
            lblJumlahItemKeranjang.setText(totalItems + " Item");
        }
        if (lblTotalHarga != null) {
            lblTotalHarga.setText(UiHelper.formatRupiah(totalHarga));
        }

        if ("KASIR".equalsIgnoreCase(LoginController.activeRole)
                && "TRANSAKSI".equalsIgnoreCase(currentViewMode)
                && transaksiPane != null && transaksiPane.getScene() != null) {
            syncCustomerDisplay(totalItems, totalHarga);
        }
    }

    private GridPane createCartRowNode(CartEntry entry) {
        GridPane grid = createRowCardGrid(
                growingColumn(150.0, 210.0),
                rangedColumn(100.0, 110.0, 120.0, HPos.CENTER),
                fixedColumn(115.0, HPos.CENTER),
                rangedColumn(110.0, 120.0, 130.0, HPos.CENTER),
                fixedColumn(45.0, HPos.CENTER));

        String displayNama = entry.isVoucher
                ? entry.menu.getNama() + " (Voucher: " + entry.kodeVoucher + ")"
                : entry.menu.getNama();
        TextField namaField = createReadOnlyTextField(displayNama, false);

        double hargaSatuan = entry.isVoucher ? 0 : entry.menu.getHarga();
        TextField hargaField = createReadOnlyTextField(UiHelper.formatRupiah(hargaSatuan), true);

        HBox qtyBox = new HBox(4.0);
        qtyBox.setAlignment(Pos.CENTER);

        TextField qtyField = createReadOnlyTextField(String.valueOf(entry.qty), true);
        qtyField.setPrefWidth(44.0);

        if (entry.isVoucher) {
            qtyBox.getChildren().add(qtyField);
        } else {
            Button minusBtn = new Button("-");
            minusBtn.getStyleClass().add("stepper-btn");
            Button plusBtn = new Button("+");
            plusBtn.getStyleClass().add("stepper-btn");

            minusBtn.setOnAction(e -> {
                if (entry.qty > 1) {
                    entry.qty--;
                    renderKeranjangRows();
                }
            });
            plusBtn.setOnAction(e -> {
                entry.qty++;
                renderKeranjangRows();
            });
            qtyBox.getChildren().addAll(minusBtn, qtyField, plusBtn);
        }

        double subtotal = hargaSatuan * entry.qty;
        TextField subtotalField = createReadOnlyTextField(
                entry.isVoucher ? "GRATIS" : UiHelper.formatRupiah(subtotal), true);
        if (entry.isVoucher) {
            UiHelper.setSingleStyleClass(subtotalField, "badge-success", STATUS_BADGE_CLASSES);
        }

        Button deleteBtn = UiHelper.createTrashButton(() -> {
            if (entry.isVoucher && entry.kodeVoucher != null) {
                voucherDiklaimList.remove(entry.kodeVoucher);
            }
            keranjangEntries.remove(entry);
            renderKeranjangRows();
        });

        grid.add(namaField, 0, 0);
        grid.add(hargaField, 1, 0);
        grid.add(qtyBox, 2, 0);
        grid.add(subtotalField, 3, 0);
        grid.add(deleteBtn, 4, 0);
        return grid;
    }

    @FXML
    private void handleResetKeranjang() {
        keranjangEntries.clear();
        voucherDiklaimList.clear();
        renderKeranjangRows();
    }

    private void resetDataPelanggan() {
        activeMember = null;
        if (isMemberCheckBox != null) {
            isMemberCheckBox.setSelected(false);
        }
        if (idMemberField != null) {
            idMemberField.clear();
            idMemberField.setDisable(true);
        }
        if (cariMemberBtn != null) {
            cariMemberBtn.setDisable(true);
        }
        if (namaPelangganField != null) {
            namaPelangganField.setEditable(true);
            namaPelangganField.clear();
        }
        if (dineInRadio != null) {
            dineInRadio.setSelected(false);
        }
        if (takeawayRadio != null) {
            takeawayRadio.setSelected(false);
        }
        if (noMejaField != null) {
            noMejaField.clear();
            noMejaField.setDisable(true);
            noMejaField.setPromptText("Pilih Dine In / Takeaway");
        }
        if (kodeVoucherField != null) {
            kodeVoucherField.clear();
        }
        if (lblInfoMember != null) {
            UiHelper.setSingleStyleClass(lblInfoMember, "badge-neutral", MEMBER_INFO_CLASSES);
            lblInfoMember.setText("Status: Pelanggan Umum (Non-Member)");
        }
    }

    @FXML
    private void handleProsesTransaksi() {
        if (keranjangEntries.isEmpty()) {
            showAlert("Keranjang Kosong", "Tambahkan minimal 1 pesanan ke dalam keranjang terlebih dahulu!");
            return;
        }

        boolean isDineIn = dineInRadio != null && dineInRadio.isSelected();
        boolean isTakeaway = takeawayRadio != null && takeawayRadio.isSelected();
        if (!isDineIn && !isTakeaway) {
            showAlert("Tipe Pesanan Belum Dipilih",
                    "Silakan pilih Tipe Pesanan (Dine In atau Takeaway) terlebih dahulu!");
            return;
        }

        int noMeja = 0;
        if (!isTakeaway) {
            String mejaText = safeTrim(noMejaField.getText());
            if (mejaText.isEmpty()) {
                showAlert("No Meja Wajib Diisi", "Silakan isi No Meja (antara 1 sampai 99) untuk Dine In!");
                noMejaField.requestFocus();
                return;
            }
            try {
                noMeja = Integer.parseInt(mejaText);
                if (noMeja < 1 || noMeja > 99) {
                    showAlert("No Meja Tidak Valid", "No Meja harus berada di antara 1 sampai 99!");
                    noMejaField.requestFocus();
                    return;
                }
            } catch (NumberFormatException e) {
                showAlert("No Meja Tidak Valid", "No Meja harus berupa angka bulat 1 sampai 99!");
                noMejaField.requestFocus();
                return;
            }
        }

        Pelanggan pelangganTransaksi;
        if (isMemberCheckBox.isSelected()) {
            if (activeMember == null) {
                showAlert("Member Belum Dipilih", "Klik tombol Cari untuk memverifikasi ID Member terlebih dahulu!");
                idMemberField.requestFocus();
                return;
            }
            pelangganTransaksi = activeMember;
            pelangganTransaksi.setNoMeja(noMeja);
        } else {
            String nama = safeTrim(namaPelangganField.getText());
            if (nama.isEmpty()) {
                showAlert("Nama Pelanggan Kosong", "Silakan isi Nama Pelanggan terlebih dahulu!");
                namaPelangganField.requestFocus();
                return;
            }
            pelangganTransaksi = new Pelanggan(nama, noMeja);
        }

        Kasir kasir = LoginController.activeKasir != null ? LoginController.activeKasir : new Kasir("kasir");
        ArrayList<ItemPesanan> listPesanan = new ArrayList<>();
        for (CartEntry entry : keranjangEntries) {
            listPesanan.add(buildItemPesanan(entry));
        }

        int poinSebelum = pelangganTransaksi.getPoin();
        int akumulasiSebelum = pelangganTransaksi.getAkumulasiPoin();
        Struk strukBaru = new Struk(kasir, pelangganTransaksi, listPesanan);

        if (strukBaru.getTotalHarga() > 0) {
            CustomerDisplayWindow.showQrisPayment(
                    strukBaru.getIdTransaksi(),
                    strukBaru.getFormattedPelanggan(),
                    strukBaru.getTotalHarga());

            boolean pembayaranDiterima = tampilkanPopupKonfirmasiQris(strukBaru);
            if (!pembayaranDiterima) {
                pelangganTransaksi.setPoin(poinSebelum);
                pelangganTransaksi.setAkumulasiPoin(akumulasiSebelum);
                CustomerDisplayWindow.cancelQrisPayment();
                return;
            }
        }

        try {
            strukDAO.simpanStruk(strukBaru, voucherDiklaimList);

            keranjangEntries.clear();
            voucherDiklaimList.clear();
            resetDataPelanggan();
            renderKeranjangRows();
            CustomerDisplayWindow.showPaymentSuccess(strukBaru.getIdTransaksi(), strukBaru.getTotalHarga());

            Scene activeScene = getActiveScene();
            List<String> stylesheets = activeScene != null ? activeScene.getStylesheets() : null;
            ReceiptPrinterService.showPrintReceiptPopup(getActiveWindow(), stylesheets, strukBaru);
        } catch (SQLException e) {
            pelangganTransaksi.setPoin(poinSebelum);
            pelangganTransaksi.setAkumulasiPoin(akumulasiSebelum);
            CustomerDisplayWindow.cancelQrisPayment();
            showAlert("Transaksi Gagal", e.getMessage());
        }
    }

    private boolean tampilkanPopupKonfirmasiQris(Struk struk) {
        AtomicBoolean diterima = new AtomicBoolean(false);
        Stage dialog = UiHelper.createTransparentModalStage(getActiveWindow(), "Konfirmasi Pembayaran QRIS");

        SVGPath qrSvg = new SVGPath();
        qrSvg.setContent(UiHelper.QR_ICON_PATH);
        qrSvg.setFill(Color.web("#3F8C35"));
        qrSvg.setScaleX(1.25);
        qrSvg.setScaleY(1.25);

        StackPane iconCircle = new StackPane(qrSvg);
        iconCircle.setPrefSize(56.0, 56.0);
        iconCircle.setMaxSize(56.0, 56.0);
        iconCircle.getStyleClass().add("dialog-icon-success");

        Label titleLbl = new Label("MENUNGGU PEMBAYARAN QRIS");
        titleLbl.getStyleClass().add("dialog-title");

        String subText = CustomerDisplayWindow.isOpen()
                ? "Kode QRIS sedang ditampilkan pada layar pelanggan\nKonfirmasi setelah pembayaran masuk"
                : "Layar pelanggan sedang dinonaktifkan\nKonfirmasi setelah pembayaran QRIS masuk";
        Label subLbl = new Label(subText);
        subLbl.setWrapText(true);
        subLbl.setAlignment(Pos.CENTER);
        subLbl.getStyleClass().add("dialog-subtitle");

        Label totalLbl = new Label(UiHelper.formatRupiah(struk.getTotalHarga()));
        totalLbl.getStyleClass().add("total-price-label");

        Label infoLbl = new Label(struk.getFormattedPelanggan() + "\nNo. Transaksi: " + struk.getIdTransaksi());
        infoLbl.setWrapText(true);
        infoLbl.setAlignment(Pos.CENTER);
        infoLbl.getStyleClass().add("field-label");
        infoLbl.setStyle("-fx-text-alignment: center;");

        VBox infoCard = new VBox(6.0, totalLbl, infoLbl);
        infoCard.setAlignment(Pos.CENTER);
        infoCard.setMaxWidth(Double.MAX_VALUE);
        infoCard.getStyleClass().add("dialog-badge-success");

        Button btnBatal = new Button("Batal");
        btnBatal.getStyleClass().add("back-btn");
        btnBatal.setPrefHeight(38.0);
        btnBatal.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(btnBatal, Priority.ALWAYS);
        btnBatal.setOnAction(e -> {
            diterima.set(false);
            dialog.close();
        });

        Button btnKonfirmasi = new Button("Pembayaran Diterima");
        btnKonfirmasi.setGraphic(UiHelper.createSvgIcon(UiHelper.CHECK_ICON_PATH, 0.68, "btn-icon-light"));
        btnKonfirmasi.setGraphicTextGap(6.0);
        btnKonfirmasi.getStyleClass().add("btn-success");
        btnKonfirmasi.setPrefHeight(38.0);
        btnKonfirmasi.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(btnKonfirmasi, Priority.ALWAYS);
        btnKonfirmasi.setOnAction(e -> {
            diterima.set(true);
            dialog.close();
        });

        HBox actionBox = new HBox(12.0, btnBatal, btnKonfirmasi);
        actionBox.setAlignment(Pos.CENTER);
        actionBox.setPadding(new Insets(4.0, 0, 0, 0));

        VBox card = new VBox(14.0, iconCircle, titleLbl, subLbl, infoCard, actionBox);
        card.setAlignment(Pos.TOP_CENTER);
        card.setPadding(new Insets(24.0, 26.0, 22.0, 26.0));
        card.setPrefWidth(420.0);
        card.getStyleClass().add("dialog-card");

        Scene activeScene = getActiveScene();
        List<String> stylesheets = activeScene != null ? activeScene.getStylesheets() : null;
        dialog.setScene(UiHelper.createTransparentDialogScene(card, dialog, stylesheets, () -> {
            diterima.set(false);
            dialog.close();
        }, null));
        dialog.setResizable(false);
        dialog.showAndWait();
        return diterima.get();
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

        String activeMemberId = (LoginController.activeMember != null
                && LoginController.activeMember.getIdPelanggan() != null)
                        ? LoginController.activeMember.getIdPelanggan().trim().toUpperCase()
                        : "";
        String activeKasirUsername = (LoginController.activeKasir != null
                && LoginController.activeKasir.getUsername() != null)
                        ? LoginController.activeKasir.getUsername().trim()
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

        item.kasirName = kasir;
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

    @FXML
    private void handleBukaScannerBarcode() {
        Scene scene = (kodeVoucherField != null && kodeVoucherField.getScene() != null)
                ? kodeVoucherField.getScene()
                : getActiveScene();
        List<String> stylesheets = scene != null ? scene.getStylesheets() : null;
        WebcamScannerService.openScannerDialog(scene != null ? scene.getWindow() : null, stylesheets, decoded -> {
            if (kodeVoucherField != null) {
                kodeVoucherField.setText(decoded);
            }
            klaimVoucherByKode(decoded);
        });
    }
}