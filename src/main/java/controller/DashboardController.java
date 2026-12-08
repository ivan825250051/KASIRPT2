package main.java.controller;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import main.java.database.PersonDAO;
import main.java.model.Pelanggan;
import main.java.util.PasswordHelper;
import main.java.util.ResourceHelper;
import main.java.util.UiHelper;
import main.java.view.CustomerDisplayWindow;

public class DashboardController {
    @FXML
    private Label lblActiveKasir;
    @FXML
    private StackPane mainContentPane;
    @FXML
    private Button btnStruk;
    @FXML
    private Button btnRiwayatStruk;
    @FXML
    private Button btnMenu;
    @FXML
    private Button btnPerson;
    @FXML
    private Button btnKasir;
    @FXML
    private Button btnVoucher;
    @FXML
    private Button btnRiwayatVoucher;
    @FXML
    private Button btnDaftarMenu;

    private final PersonDAO personDAO = new PersonDAO();
    private final PengelolaUndoManager undoManager = new PengelolaUndoManager();
    private final Map<String, Node> viewCache = new HashMap<>();
    private boolean isLoggedOut = false;

    @FXML
    public void initialize() {
        isLoggedOut = false;
        viewCache.clear();
        if (mainContentPane != null) {
            mainContentPane.getChildren().clear();
        }

        String role = LoginController.activeRole != null ? LoginController.activeRole : "";

        if ("MEMBER".equals(role) && LoginController.activeMember != null) {
            configureMemberDashboard();
        } else if ("KASIR".equals(role) && LoginController.activeKasir != null) {
            configureKasirDashboard();
        } else if ("PENGELOLA".equals(role) && LoginController.activeKasir != null) {
            configurePengelolaDashboard();
        }
    }

    private void configureMemberDashboard() {
        if (lblActiveKasir != null) {
            lblActiveKasir.setText("Member: " + LoginController.activeMember.getIdPelanggan() + "\n("
                    + LoginController.activeMember.getNama() + ")");
        }
        if (btnVoucher != null) {
            btnVoucher.setText("Tukar Poin");
        }
        if (btnRiwayatStruk != null) {
            btnRiwayatStruk.setText("Riwayat Pesanan");
            tampilkanButton(btnRiwayatStruk);
            moveButtonAfter(btnRiwayatStruk, btnRiwayatVoucher);
        }

        sembunyikanButton(btnStruk);
        sembunyikanButton(btnMenu);
        sembunyikanButton(btnPerson);
        sembunyikanButton(btnKasir);

        Platform.runLater(() -> {
            handleOpenVoucher();
            preloadViewsSequentially(Arrays.asList(
                    () -> openVoucherTab("Riwayat Voucher", "RIWAYAT_VOUCHER", false),
                    () -> openStrukTab("Riwayat Pesanan", "RIWAYAT_MEMBER", false),
                    () -> openVoucherTab("Daftar Menu Restoran", "DAFTAR_MENU", false)), 0);
        });
    }

    private void configureKasirDashboard() {
        if (lblActiveKasir != null) {
            lblActiveKasir.setText("Kasir: " + LoginController.activeKasir.getUsername());
        }
        if (btnRiwayatStruk != null) {
            btnRiwayatStruk.setText("Riwayat Struk");
            tampilkanButton(btnRiwayatStruk);
        }
        if (btnPerson != null) {
            btnPerson.setText("Buat Member");
            tampilkanButton(btnPerson);
        }
        if (btnDaftarMenu != null) {
            btnDaftarMenu.setText("Daftar Menu");
            tampilkanButton(btnDaftarMenu);
        }

        sembunyikanButton(btnMenu);
        sembunyikanButton(btnKasir);
        sembunyikanButton(btnVoucher);
        sembunyikanButton(btnRiwayatVoucher);

        Platform.runLater(() -> {
            CustomerDisplayWindow.open();
            handleOpenStruk();
            preloadViewsSequentially(Arrays.asList(
                    () -> openStrukTab("Riwayat Struk", "RIWAYAT", false),
                    () -> openKasirBuatMemberTab(false),
                    () -> openVoucherTab("Daftar Menu Restoran", "DAFTAR_MENU", false)), 0);
        });
    }

    private void configurePengelolaDashboard() {
        if (lblActiveKasir != null) {
            lblActiveKasir.setText("Pengelola: " + LoginController.activeKasir.getUsername());
        }
        if (btnPerson != null) {
            btnPerson.setText("Kelola Member");
        }
        if (btnVoucher != null) {
            btnVoucher.setText("Kelola Voucher");
        }
        if (btnRiwayatStruk != null) {
            btnRiwayatStruk.setText("Kelola Transaksi");
            tampilkanButton(btnRiwayatStruk);
            moveButtonAfter(btnRiwayatStruk, btnVoucher);
        }

        sembunyikanButton(btnStruk);
        sembunyikanButton(btnRiwayatVoucher);
        sembunyikanButton(btnDaftarMenu);

        Platform.runLater(() -> {
            handleOpenMenu();
            preloadViewsSequentially(Arrays.asList(
                    () -> openPersonTab("Kelola Member", false, false),
                    () -> openPersonTab("Kelola Kasir", true, false),
                    () -> openVoucherTab("Kelola Voucher", "PENGELOLA", false),
                    () -> openStrukTab("Kelola Transaksi", "KELOLA_TRANSAKSI", false)), 0);
        });
    }

    private void moveButtonAfter(Button target, Button anchor) {
        if (target != null && target.getParent() instanceof VBox && anchor != null) {
            VBox sidebar = (VBox) target.getParent();
            sidebar.getChildren().remove(target);
            int idx = sidebar.getChildren().indexOf(anchor);
            if (idx >= 0) {
                sidebar.getChildren().add(idx + 1, target);
            } else {
                sidebar.getChildren().add(target);
            }
        }
    }

    private void preloadViewsSequentially(List<Runnable> tasks, int index) {
        if (isLoggedOut || index >= tasks.size()) {
            return;
        }
        Platform.runLater(() -> {
            if (isLoggedOut || mainContentPane == null) {
                return;
            }
            try {
                tasks.get(index).run();
            } catch (Exception ignored) {
            }
            preloadViewsSequentially(tasks, index + 1);
        });
    }

    private void registerView(String title, Node content, boolean selectNow) {
        if (mainContentPane == null || content == null) {
            return;
        }
        content.setVisible(false);
        content.setManaged(false);
        viewCache.put(title, content);
        mainContentPane.getChildren().add(content);
        if (selectNow) {
            showView(title);
        }
    }

    private void showView(String title) {
        if (mainContentPane == null) {
            return;
        }
        Node target = viewCache.get(title);
        if (target == null) {
            return;
        }
        for (Node child : mainContentPane.getChildren()) {
            boolean isTarget = (child == target);
            child.setVisible(isTarget);
            child.setManaged(isTarget);
        }
        target.toFront();
    }

    private void tampilkanButton(Button btn) {
        if (btn != null) {
            btn.setVisible(true);
            btn.setManaged(true);
        }
    }

    private void sembunyikanButton(Button btn) {
        if (btn != null) {
            btn.setVisible(false);
            btn.setManaged(false);
        }
    }

    private void setActiveButton(Button activeBtn) {
        Button[] buttons = { btnStruk, btnRiwayatStruk, btnMenu, btnPerson, btnKasir, btnVoucher, btnRiwayatVoucher,
                btnDaftarMenu };
        for (Button btn : buttons) {
            if (btn != null) {
                btn.getStyleClass().removeAll("sidebar-btn", "sidebar-btn-active");
                btn.getStyleClass().add(btn == activeBtn ? "sidebar-btn-active" : "sidebar-btn");
            }
        }
    }

    @FXML
    private void handleOpenPerson() {
        setActiveButton(btnPerson);
        if ("KASIR".equals(LoginController.activeRole)) {
            openKasirBuatMemberTab(true);
        } else {
            openPersonTab("Kelola Member", false, true);
        }
    }

    @FXML
    private void handleOpenKasir() {
        setActiveButton(btnKasir);
        openPersonTab("Kelola Kasir", true, true);
    }

    @FXML
    private void handleOpenMenu() {
        setActiveButton(btnMenu);
        openTab("Kelola Menu", "/resources/menu_table.fxml", true);
    }

    @FXML
    private void handleOpenVoucher() {
        setActiveButton(btnVoucher);
        if ("PENGELOLA".equals(LoginController.activeRole)) {
            openVoucherTab("Kelola Voucher", "PENGELOLA", true);
        } else {
            openVoucherTab("Tukar Poin", "TUKAR_POIN", true);
        }
    }

    @FXML
    private void handleOpenRiwayatVoucher() {
        setActiveButton(btnRiwayatVoucher);
        openVoucherTab("Riwayat Voucher", "RIWAYAT_VOUCHER", true);
    }

    @FXML
    private void handleOpenDaftarMenu() {
        setActiveButton(btnDaftarMenu);
        openVoucherTab("Daftar Menu Restoran", "DAFTAR_MENU", true);
    }

    @FXML
    private void handleOpenStruk() {
        setActiveButton(btnStruk);
        openStrukTab("Transaksi Kasir", "TRANSAKSI", true);
    }

    @FXML
    private void handleOpenRiwayatStruk() {
        setActiveButton(btnRiwayatStruk);
        if ("PENGELOLA".equals(LoginController.activeRole)) {
            openStrukTab("Kelola Transaksi", "KELOLA_TRANSAKSI", true);
        } else if ("MEMBER".equals(LoginController.activeRole)) {
            openStrukTab("Riwayat Pesanan", "RIWAYAT_MEMBER", true);
        } else {
            openStrukTab("Riwayat Struk", "RIWAYAT", true);
        }
    }

    private void openKasirBuatMemberTab(boolean selectNow) {
        if (mainContentPane == null) {
            return;
        }
        String title = "Buat Member Baru";
        if (viewCache.containsKey(title)) {
            if (selectNow) {
                showView(title);
            }
            return;
        }

        VBox root = new VBox(16.0);
        root.setPadding(new Insets(22.0, 24.0, 22.0, 24.0));
        root.setStyle("-fx-background-color: #f8fafc;");

        Label headerTitle = new Label("PENDAFTARAN MEMBER");
        headerTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 18px; -fx-text-fill: #0f172a;");
        Label headerSub = new Label("Daftarkan pelanggan menjadi member secara langsung");
        headerSub.setStyle("-fx-font-size: 12px; -fx-text-fill: #64748b;");

        TextField idField = new TextField();
        idField.setEditable(false);
        idField.setFocusTraversable(false);
        idField.getStyleClass().add("menu-id-readonly");

        TextField namaField = new TextField();
        namaField.setPromptText("Masukkan nama lengkap pelanggan...");
        namaField.getStyleClass().add("menu-input");

        PasswordField passField = new PasswordField();
        TextField passVisibleField = new TextField();
        HBox passBox = UiHelper.createPasswordFieldWithEye(passField, passVisibleField,
                "Masukkan password akun member...");

        PasswordField confirmPassField = new PasswordField();
        TextField confirmVisibleField = new TextField();
        HBox confirmPassBox = UiHelper.createPasswordFieldWithEye(confirmPassField, confirmVisibleField,
                "Ulangi password akun member...");

        Label statusLbl = new Label("");
        statusLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");

        VBox listMemberBox = new VBox(8.0);
        listMemberBox.setPadding(new Insets(10.0));

        Runnable refreshMemberData = () -> {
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
                    lblNama.setStyle("-fx-font-weight: bold; -fx-text-fill: #0f172a; -fx-font-size: 13px;");
                    HBox.setHgrow(lblNama, Priority.ALWAYS);

                    Label lblPoin = new Label(UiHelper.formatNumber(m.getPoin()) + " Poin");
                    lblPoin.setStyle(
                            "-fx-background-color: #dcfce7; -fx-text-fill: #16a34a; -fx-font-weight: bold; -fx-padding: 5 10 5 10; -fx-background-radius: 6px;");

                    row.getChildren().addAll(lblId, lblNama, lblPoin);
                    listMemberBox.getChildren().add(row);
                }
                idField.setText(String.format("MBR-%04d", maxNum + 1));
            } catch (Exception ex) {
                idField.setText("MBR-0001");
            }
        };
        refreshMemberData.run();

        GridPane formGrid = new GridPane();
        formGrid.setHgap(14.0);
        formGrid.setVgap(12.0);

        Label l0 = createFormLabel("ID Member Otomatis:");
        Label l1 = createFormLabel("Nama Pelanggan:");
        Label l2 = createFormLabel("Password Member:");
        Label l3 = createFormLabel("Konfirmasi Password:");

        formGrid.add(l0, 0, 0);
        formGrid.add(idField, 1, 0);
        formGrid.add(l1, 0, 1);
        formGrid.add(namaField, 1, 1);
        formGrid.add(l2, 0, 2);
        formGrid.add(passBox, 1, 2);
        formGrid.add(l3, 0, 3);
        formGrid.add(confirmPassBox, 1, 3);
        GridPane.setHgrow(idField, Priority.ALWAYS);
        GridPane.setHgrow(namaField, Priority.ALWAYS);

        Button btnSimpan = new Button("+ Daftarkan Member Baru");
        btnSimpan.getStyleClass().add("btn-success");
        btnSimpan.setOnAction(e -> {
            String id = idField.getText().trim();
            String nama = namaField.getText() != null ? namaField.getText().trim() : "";
            String pass = passField.getText() != null ? passField.getText().trim() : "";
            String confirmPass = confirmPassField.getText() != null ? confirmPassField.getText().trim() : "";

            if (nama.isEmpty() || pass.isEmpty() || confirmPass.isEmpty()) {
                showAlert("Data Belum Lengkap",
                        "Nama Pelanggan, Password, dan Konfirmasi Password wajib diisi!");
                return;
            }
            if (!pass.equals(confirmPass)) {
                showAlert("Password Tidak Cocok", "Password dan Konfirmasi Password tidak cocok!");
                return;
            }

            try {
                String hashedPass = PasswordHelper.hash(pass);
                personDAO.saveMember(new Pelanggan(id, nama, hashedPass, 0, 0, 0));

                statusLbl.setStyle("-fx-text-fill: #16a34a; -fx-font-weight: bold;");
                statusLbl.setText("✔ Member " + id + " (" + nama + ") berhasil didaftarkan!");
                namaField.clear();
                passField.clear();
                confirmPassField.clear();
                refreshMemberData.run();
            } catch (Exception ex) {
                showAlert("Gagal Menyimpan Member", "Gagal menyimpan member: " + ex.getMessage());
            }
        });

        Button btnRefresh = new Button("Refresh Daftar");
        btnRefresh.getStyleClass().add("back-btn");
        btnRefresh.setOnAction(e -> {
            statusLbl.setText("");
            refreshMemberData.run();
        });

        HBox actionBox = new HBox(10.0, btnSimpan, btnRefresh, statusLbl);
        actionBox.setAlignment(Pos.CENTER_LEFT);

        VBox formCard = new VBox(14.0, formGrid, actionBox);
        formCard.setPadding(new Insets(18.0));
        formCard.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: #e2e8f0; -fx-border-radius: 12px; -fx-background-radius: 12px;");

        Label listTitle = new Label("DAFTAR MEMBER TERDAFTAR");
        listTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #334155;");

        ScrollPane scrollPane = new ScrollPane(listMemberBox);
        scrollPane.setFitToWidth(true);
        scrollPane.getStyleClass().add("menu-list-scroll");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        root.getChildren().addAll(new VBox(2.0, headerTitle, headerSub), formCard, listTitle, scrollPane);
        registerView(title, root, selectNow);
    }

    private Label createFormLabel(String text) {
        Label lbl = new Label(text);
        lbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #334155;");
        return lbl;
    }

    private void openStrukTab(String title, String mode, boolean selectNow) {
        if (mainContentPane == null) {
            return;
        }
        if (viewCache.containsKey(title)) {
            if (selectNow) {
                showView(title);
            }
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader();
            Parent content = ResourceHelper.loadFxml(loader, "/resources/struk_table.fxml");
            StrukTableController controller = loader.getController();
            controller.setViewMode(mode);
            if ("KELOLA_TRANSAKSI".equals(mode)) {
                undoManager.attach(content, controller, "TRANSAKSI");
            }
            registerView(title, content, selectNow);
        } catch (Exception e) {
            handleLoadTabError("StrukTab", e);
        }
    }

    private void openVoucherTab(String title, String mode, boolean selectNow) {
        if (mainContentPane == null) {
            return;
        }
        if (viewCache.containsKey(title)) {
            if (selectNow) {
                showView(title);
            }
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader();
            Parent content = ResourceHelper.loadFxml(loader, "/resources/voucher_table.fxml");
            VoucherTableController controller = loader.getController();
            controller.setViewMode(mode);
            if ("PENGELOLA".equals(mode)) {
                undoManager.attach(content, controller, "VOUCHER");
            }
            registerView(title, content, selectNow);
        } catch (Exception e) {
            handleLoadTabError("VoucherTab", e);
        }
    }

    private void openPersonTab(String title, boolean isKasirMode, boolean selectNow) {
        if (mainContentPane == null) {
            return;
        }
        if (viewCache.containsKey(title)) {
            if (selectNow) {
                showView(title);
            }
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader();
            Parent content = ResourceHelper.loadFxml(loader, "/resources/person_table.fxml");
            PersonTableController controller = loader.getController();
            controller.setMode(isKasirMode);
            undoManager.attach(content, controller, isKasirMode ? "KASIR" : "MEMBER");
            registerView(title, content, selectNow);
        } catch (Exception e) {
            handleLoadTabError("PersonTab", e);
        }
    }

    private void openTab(String title, String fxmlPath, boolean selectNow) {
        if (mainContentPane == null) {
            return;
        }
        if (viewCache.containsKey(title)) {
            if (selectNow) {
                showView(title);
            }
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader();
            Parent content = ResourceHelper.loadFxml(loader, fxmlPath);
            Object controller = loader.getController();
            if ("PENGELOLA".equals(LoginController.activeRole) && controller instanceof BaseTableController) {
                undoManager.attach(content, (BaseTableController) controller, "MENU");
            }
            registerView(title, content, selectNow);
        } catch (Exception e) {
            handleLoadTabError("Tab", e);
        }
    }

    private void handleLoadTabError(String context, Exception e) {
        e.printStackTrace();
        Throwable rootCause = e;
        while (rootCause.getCause() != null) {
            rootCause = rootCause.getCause();
        }
        showAlert("Error Memuat Halaman", "Detail Error " + context + ": " + rootCause.toString());
    }

    @FXML
    private void handleLogout() {
        try {
            isLoggedOut = true;
            viewCache.clear();
            CustomerDisplayWindow.close();
            PersonDAO.stopLogoutWatchdog();
            if (LoginController.activeKasir != null) {
                personDAO.updateStatusLoginKasir(LoginController.activeKasir.getUsername(), false);
                LoginController.activeKasir.setStatusLogin(false);
                LoginController.activeKasir = null;
            }
            LoginController.activeMember = null;
            LoginController.activeRole = "";

            Stage stage = (Stage) mainContentPane.getScene().getWindow();
            double currentWidth = stage.getScene() != null ? stage.getScene().getWidth() : 1050.0;
            double currentHeight = stage.getScene() != null ? stage.getScene().getHeight() : 680.0;

            FXMLLoader loader = new FXMLLoader();
            Parent root = ResourceHelper.loadFxml(loader, "/resources/login_form.fxml");

            Scene scene = new Scene(root, currentWidth, currentHeight);
            String cssUrl = ResourceHelper.resolveUrlString("/resources/css/style.css");
            if (cssUrl != null) {
                scene.getStylesheets().add(cssUrl);
            }

            stage.setTitle("Login - Aplikasi Rock Pizza");
            stage.setScene(scene);
            stage.centerOnScreen();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showAlert(String title, String msg) {
        UiHelper.showWarningAlert(mainContentPane, title, msg);
    }
}