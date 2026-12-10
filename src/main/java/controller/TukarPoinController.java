package main.java.controller;

import java.sql.SQLException;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import main.java.database.MenuDAO;
import main.java.database.PersonDAO;
import main.java.database.VoucherDAO;
import main.java.model.Menu;
import main.java.model.Pelanggan;
import main.java.model.Voucher;
import main.java.util.SessionManager;
import main.java.util.UiHelper;
import main.java.util.VoucherBarcodeDialog;

public class TukarPoinController extends BaseTableController {
    private static final String[] SIMULASI_CLASSES = {
            "status-muted-label", "status-success-label", "status-error-label"
    };

    @FXML
    private VBox memberVoucherPane;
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

    private final VoucherDAO voucherDAO = new VoucherDAO();
    private final PersonDAO personDAO = new PersonDAO();
    private final MenuDAO menuDAO = new MenuDAO();
    private final ObservableList<Menu> menuTersediaList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        voucherDAO.ensureOwnerColumn();
        setupMemberMenuComboFormat(memberMenuComboBox);

        if (memberMenuComboBox != null) {
            memberMenuComboBox.valueProperty().addListener((obs, oldVal, newVal) -> updateSimulasiMember(newVal));
        }
        refreshData();
    }

    @Override
    protected Scene getActiveScene() {
        return memberVoucherPane != null ? memberVoucherPane.getScene() : null;
    }

    private void setupMemberMenuComboFormat(ComboBox<Menu> combo) {
        if (combo == null) {
            return;
        }
        UiHelper.configureDownwardDropdown(combo);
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

    private void updateSimulasiMember(Menu selectedMenu) {
        if (selectedMenu == null) {
            if (memberPoinButuhField != null) {
                memberPoinButuhField.clear();
            }
            if (lblSimulasiPoin != null) {
                UiHelper.setSingleStyleClass(lblSimulasiPoin, "status-muted-label", SIMULASI_CLASSES);
                lblSimulasiPoin.setText("Silakan pilih menu terlebih dahulu");
            }
            return;
        }

        int poinButuh = Math.round(selectedMenu.getHarga());
        if (memberPoinButuhField != null) {
            memberPoinButuhField.setText(UiHelper.formatNumber(poinButuh) + " Poin (Setara "
                    + UiHelper.formatRupiah(poinButuh) + ")");
        }

        Pelanggan currentMember = SessionManager.getActiveMember();
        int poinDimiliki = currentMember != null ? currentMember.getPoin() : 0;

        if (lblSimulasiPoin != null) {
            if (poinDimiliki >= poinButuh) {
                int sisa = poinDimiliki - poinButuh;
                UiHelper.setSingleStyleClass(lblSimulasiPoin, "status-success-label", SIMULASI_CLASSES);
                lblSimulasiPoin.setText("Poin mencukupi! Estimasi sisa poin Anda setelah ditukar: "
                        + UiHelper.formatNumber(sisa) + " Poin");
            } else {
                int kurang = poinButuh - poinDimiliki;
                UiHelper.setSingleStyleClass(lblSimulasiPoin, "status-error-label", SIMULASI_CLASSES);
                lblSimulasiPoin.setText("Poin belum cukup (Kurang " + UiHelper.formatNumber(kurang) + " Poin lagi)");
            }
        }
    }

    @FXML
    @Override
    public void refreshData() {
        try {
            List<Menu> allMenus = menuDAO.getAllMenu();
            menuTersediaList.clear();
            for (Menu m : allMenus) {
                if (m.getStatus()) {
                    menuTersediaList.add(m);
                }
            }

            if (memberMenuComboBox != null) {
                memberMenuComboBox.setItems(menuTersediaList);
            }

            Pelanggan active = SessionManager.getActiveMember();
            if (active != null) {
                Pelanggan freshMember = personDAO.cariMember(active.getIdPelanggan());
                if (freshMember != null) {
                    SessionManager.updateActiveMember(freshMember);
                    active = freshMember;
                }

                if (lblMemberIdentity != null) {
                    lblMemberIdentity.setText(active.getIdPelanggan() + " - " + active.getNama());
                }
                if (lblMemberPoinAktif != null) {
                    lblMemberPoinAktif.setText(UiHelper.formatNumber(active.getPoin()) + " Poin");
                }
                if (lblMemberAkumulasi != null) {
                    lblMemberAkumulasi.setText(UiHelper.formatNumber(active.getAkumulasiPoin()) + " Poin");
                }
                updateSimulasiMember(memberMenuComboBox != null ? memberMenuComboBox.getValue() : null);
            }
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    @FXML
    private void handleTukarPoinMember() {
        Pelanggan member = SessionManager.getActiveMember();
        Menu menu = memberMenuComboBox.getValue();

        if (member == null) {
            showAlert("Peringatan", "Sesi member tidak ditemukan, Silakan login ulang");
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
                            + menu.getNama() + " (" + UiHelper.formatNumber(poinButuh) + " Poin)");
            return;
        }

        String kode = VoucherBarcodeDialog.generateKodeVoucher(menu.getId());
        try {
            Voucher v = new Voucher(kode, menu, false, member);
            voucherDAO.tukarPoinKeVoucher(member, poinButuh, v);

            memberMenuComboBox.setValue(null);
            refreshData();
            VoucherBarcodeDialog.show(getActiveWindow(), v, menu);
        } catch (SQLException e) {
            showAlert("Gagal Menukar Poin", e.getMessage());
        }
    }
}