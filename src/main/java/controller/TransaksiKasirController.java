package main.java.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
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
import main.java.util.FormatUtil;
import main.java.util.IconPaths;
import main.java.util.InputFilterUtil;
import main.java.util.ModalDialogHelper;
import main.java.util.ReceiptPrinterService;
import main.java.util.SessionManager;
import main.java.util.UiComponentFactory;
import main.java.util.WebcamScannerService;
import main.java.view.CustomerDisplayWindow;

public class TransaksiKasirController extends BaseTableController {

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

    private TextField jumlahField;

    private final MenuDAO menuDAO = new MenuDAO();
    private final PersonDAO personDAO = new PersonDAO();
    private final VoucherDAO voucherDAO = new VoucherDAO();
    private final StrukDAO strukDAO = new StrukDAO();

    private final ObservableList<Menu> allAvailableMenus = FXCollections.observableArrayList();
    private final List<CartEntry> keranjangEntries = new ArrayList<>();
    private final List<String> voucherDiklaimList = new ArrayList<>();

    // Strong reference agar listener tidak dihapus GC karena disimpan sebagai WeakReference di CustomerDisplayWindow
    private final Consumer<Boolean> displayStateListener = this::updateCustomerDisplayToggleButton;

    private Pelanggan activeMember = null;

    private static class CartEntry {
        Menu menu;
        int qty;
        boolean isVoucher;
        String kodeVoucher;
    }

    @FXML
    public void initialize() {
        strukDAO.ensureSudahDiambilColumn();
        InputFilterUtil.applyNumericOnlyFilter(noMejaField, 2);
        setupMemberIdPrefixFormatter();
        setupQtyInputStepper();
        setupMenuComboBox();

        if (btnToggleCustomerDisplay != null) {
            CustomerDisplayWindow.addStateListener(displayStateListener);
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

        if (namaPelangganField != null) {
            namaPelangganField.textProperty().addListener((obs, oldVal, newVal) -> {
                if (SessionManager.isKasir()
                        && transaksiPane != null && transaksiPane.getScene() != null) {
                    CustomerDisplayWindow.updateCustomerName(newVal);
                }
            });
        }

        updateCustomerDisplayToggleButton(CustomerDisplayWindow.isOpen());
        refreshData();
    }

    @Override
    protected Scene getActiveScene() {
        if (lblTotalHarga != null && lblTotalHarga.getScene() != null) {
            return lblTotalHarga.getScene();
        }
        return transaksiPane != null ? transaksiPane.getScene() : null;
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
        btnToggleCustomerDisplay.setGraphic(UiComponentFactory.createSvgIcon(
                isOpen ? IconPaths.MONITOR_ICON_PATH : IconPaths.MONITOR_OFF_ICON_PATH,
                0.65,
                "display-toggle-icon"));
        btnToggleCustomerDisplay.setGraphicTextGap(6.0);
        UiComponentFactory.setSingleStyleClass(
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
        InputFilterUtil.applyMemberIdPrefixFilter(idMemberField,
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
        InputFilterUtil.applyNumericOnlyFilter(jumlahField, 3);

        HBox stepper = UiComponentFactory.createNumberStepper(jumlahField, 1, 1, false);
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
        UiComponentFactory.configureComboBoxCells(
                menuComboBox,
                "-- Pilih Menu Restoran --",
                item -> item.getId() + " - " + item.getNama() + " (" + FormatUtil.formatRupiah(item.getHarga()) + ")",
                item -> item.getNama() + " — " + FormatUtil.formatRupiah(item.getHarga()));
    }

    private void applyMenuComboButtonCell() {
        UiComponentFactory.applyComboButtonCell(
                menuComboBox,
                "-- Pilih Menu Restoran --",
                item -> item.getNama() + " — " + FormatUtil.formatRupiah(item.getHarga()));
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
            renderKeranjangRows();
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
            idMemberField.setText(FormatUtil.MEMBER_PREFIX);
            namaPelangganField.clear();
            UiComponentFactory.setSingleStyleClass(lblInfoMember, "badge-info", MEMBER_INFO_CLASSES);
            lblInfoMember.setText("Ketik 4 digit ID Member lalu tekan Enter atau klik Cari");
            Platform.runLater(() -> {
                idMemberField.requestFocus();
                idMemberField.positionCaret(idMemberField.getText().length());
            });
        } else {
            activeMember = null;
            idMemberField.clear();
            namaPelangganField.clear();
            UiComponentFactory.setSingleStyleClass(lblInfoMember, "badge-neutral", MEMBER_INFO_CLASSES);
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
                UiComponentFactory.setSingleStyleClass(lblInfoMember, "badge-success", MEMBER_INFO_CLASSES);
                lblInfoMember.setText("✔ Member Ditemukan: " + p.getNama() + " | Poin Aktif: "
                        + FormatUtil.formatNumber(p.getPoin()) + " Poin");
            } else {
                activeMember = null;
                namaPelangganField.clear();
                UiComponentFactory.setSingleStyleClass(lblInfoMember, "badge-danger", MEMBER_INFO_CLASSES);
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

        updateCartSummaryAndDisplay();
    }

    private void updateCartSummaryAndDisplay() {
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
            lblTotalHarga.setText(FormatUtil.formatRupiah(totalHarga));
        }

        if (SessionManager.isKasir() && transaksiPane != null && transaksiPane.getScene() != null) {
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
        TextField hargaField = createReadOnlyTextField(FormatUtil.formatRupiah(hargaSatuan), true);

        HBox qtyBox = new HBox(4.0);
        qtyBox.setAlignment(Pos.CENTER);

        TextField qtyField = createReadOnlyTextField(String.valueOf(entry.qty), true);
        qtyField.setPrefWidth(44.0);

        double subtotal = hargaSatuan * entry.qty;
        TextField subtotalField = createReadOnlyTextField(
                entry.isVoucher ? "GRATIS" : FormatUtil.formatRupiah(subtotal), true);
        if (entry.isVoucher) {
            UiComponentFactory.setSingleStyleClass(subtotalField, "badge-success", STATUS_BADGE_CLASSES);
        }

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
                    qtyField.setText(String.valueOf(entry.qty));
                    subtotalField.setText(FormatUtil.formatRupiah(hargaSatuan * entry.qty));
                    updateCartSummaryAndDisplay();
                }
            });
            plusBtn.setOnAction(e -> {
                entry.qty++;
                qtyField.setText(String.valueOf(entry.qty));
                subtotalField.setText(FormatUtil.formatRupiah(hargaSatuan * entry.qty));
                updateCartSummaryAndDisplay();
            });
            qtyBox.getChildren().addAll(minusBtn, qtyField, plusBtn);
        }

        Button deleteBtn = UiComponentFactory.createTrashButton(() -> {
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
            UiComponentFactory.setSingleStyleClass(lblInfoMember, "badge-neutral", MEMBER_INFO_CLASSES);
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

        Kasir kasir = SessionManager.getActiveKasir() != null ? SessionManager.getActiveKasir() : new Kasir("kasir");
        List<ItemPesanan> listPesanan = new ArrayList<>();
        for (CartEntry entry : keranjangEntries) {
            listPesanan.add(buildItemPesanan(entry));
        }

        // Konstruktor Struk bebas side effect: tidak mengubah poin pelanggan sebelum transaksi di-commit
        Struk strukBaru = new Struk(kasir, pelangganTransaksi, listPesanan);

        if (strukBaru.getTotalHarga() > 0) {
            CustomerDisplayWindow.showQrisPayment(
                    strukBaru.getIdTransaksi(),
                    strukBaru.getFormattedPelanggan(),
                    strukBaru.getTotalHarga());

            boolean pembayaranDiterima = tampilkanPopupKonfirmasiQris(strukBaru);
            if (!pembayaranDiterima) {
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
            CustomerDisplayWindow.cancelQrisPayment();
            showAlert("Transaksi Gagal", e.getMessage());
        }
    }

    private boolean tampilkanPopupKonfirmasiQris(Struk struk) {
        AtomicBoolean diterima = new AtomicBoolean(false);
        Stage dialog = ModalDialogHelper.createTransparentModalStage(getActiveWindow(), "Konfirmasi Pembayaran QRIS");

        SVGPath qrSvg = new SVGPath();
        qrSvg.setContent(IconPaths.QR_ICON_PATH);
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

        Label totalLbl = new Label(FormatUtil.formatRupiah(struk.getTotalHarga()));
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
        btnKonfirmasi.setGraphic(UiComponentFactory.createSvgIcon(IconPaths.CHECK_ICON_PATH, 0.68, "btn-icon-light"));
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
        dialog.setScene(ModalDialogHelper.createTransparentDialogScene(card, dialog, stylesheets, () -> {
            diterima.set(false);
            dialog.close();
        }, null));
        dialog.setResizable(false);
        dialog.showAndWait();
        return diterima.get();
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