package main.java.controller;

import java.util.List;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import main.java.database.PersonDAO;
import main.java.model.Pelanggan;
import main.java.util.PasswordHelper;
import main.java.util.UiHelper;

public class BuatMemberController {

    @FXML
    private VBox rootPane;
    @FXML
    private GridPane formGrid;
    @FXML
    private TextField idField;
    @FXML
    private TextField namaField;
    @FXML
    private Label statusLbl;
    @FXML
    private VBox listMemberBox;

    private final PersonDAO personDAO = new PersonDAO();
    private PasswordField passField;
    private PasswordField confirmPassField;

    @FXML
    public void initialize() {
        passField = new PasswordField();
        TextField passVisibleField = new TextField();
        HBox passBox = UiHelper.createPasswordFieldWithEye(
                passField, passVisibleField, "Masukkan password akun member...");

        confirmPassField = new PasswordField();
        TextField confirmVisibleField = new TextField();
        HBox confirmPassBox = UiHelper.createPasswordFieldWithEye(
                confirmPassField, confirmVisibleField, "Ulangi password akun member...");

        formGrid.add(passBox, 1, 2);
        formGrid.add(confirmPassBox, 1, 3);

        refreshMemberData();
    }

    @FXML
    private void handleSimpanMember() {
        String id = idField.getText() != null ? idField.getText().trim() : "";
        String nama = namaField.getText() != null ? namaField.getText().trim() : "";
        String pass = passField.getText() != null ? passField.getText().trim() : "";
        String confirmPass = confirmPassField.getText() != null ? confirmPassField.getText().trim() : "";

        if (nama.isEmpty() || pass.isEmpty() || confirmPass.isEmpty()) {
            UiHelper.showWarningAlert(rootPane, "Data Belum Lengkap",
                    "Nama Pelanggan, Password, dan Konfirmasi Password wajib diisi!");
            return;
        }
        if (!pass.equals(confirmPass)) {
            UiHelper.showWarningAlert(rootPane, "Password Tidak Cocok",
                    "Password dan Konfirmasi Password tidak cocok!");
            return;
        }

        try {
            String hashedPass = PasswordHelper.hash(pass);
            personDAO.saveMember(new Pelanggan(id, nama, hashedPass, 0, 0, 0));

            statusLbl.setText("✔ Member " + id + " (" + nama + ") berhasil didaftarkan!");
            namaField.clear();
            passField.clear();
            confirmPassField.clear();
            refreshMemberData();
        } catch (Exception ex) {
            UiHelper.showWarningAlert(rootPane, "Gagal Menyimpan Member",
                    "Gagal menyimpan member: " + ex.getMessage());
        }
    }

    @FXML
    private void handleRefreshDaftar() {
        statusLbl.setText("");
        refreshMemberData();
    }

    private void refreshMemberData() {
        try {
            List<Pelanggan> members = personDAO.getAllMember();
            int maxNum = 0;
            listMemberBox.getChildren().clear();
            for (Pelanggan m : members) {
                String mid = m.getIdPelanggan() != null ? m.getIdPelanggan().trim().toUpperCase() : "";
                if (mid.startsWith(UiHelper.MEMBER_PREFIX)) {
                    try {
                        int n = Integer.parseInt(mid.substring(4).replaceAll("[^0-9]", ""));
                        if (n > maxNum) {
                            maxNum = n;
                        }
                    } catch (Exception ignored) {
                    }
                }

                HBox row = new HBox(12.0);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("menu-row-card");

                Label lblId = new Label(m.getIdPelanggan());
                lblId.getStyleClass().add("menu-id-readonly");
                lblId.setPrefWidth(110.0);

                Label lblNama = new Label(m.getNama());
                lblNama.getStyleClass().add("section-title");
                lblNama.setStyle("-fx-font-size: 13px;");
                HBox.setHgrow(lblNama, Priority.ALWAYS);

                Label lblPoin = new Label(UiHelper.formatNumber(m.getPoin()) + " Poin");
                lblPoin.getStyleClass().add("badge-success");

                row.getChildren().addAll(lblId, lblNama, lblPoin);
                listMemberBox.getChildren().add(row);
            }
            idField.setText(String.format("MBR-%04d", maxNum + 1));
        } catch (Exception ex) {
            idField.setText("MBR-0001");
        }
    }
}