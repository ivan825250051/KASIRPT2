package main.java.controller;

import java.io.InputStream;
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
import javafx.scene.control.Separator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import main.java.database.PersonDAO;
import main.java.model.Kasir;
import main.java.util.ResourceHelper;
import main.java.util.SessionManager;
import main.java.util.ThemeManager;
import main.java.util.UiHelper;
import main.java.util.VoiceAnnouncementService;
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
    @FXML
    private Button btnThemeToggle;

    private final PersonDAO personDAO = new PersonDAO();
    private final PengelolaUndoManager undoManager = new PengelolaUndoManager();
    private final Map<String, Node> viewCache = new HashMap<>();
    private boolean isLoggedOut = false;

    @FXML
    public void initialize() {
        isLoggedOut = false;
        viewCache.clear();
        ThemeManager.syncToggleButton(btnThemeToggle);

        if (mainContentPane != null) {
            mainContentPane.getChildren().clear();
        }

        if (SessionManager.isMember() && SessionManager.getActiveMember() != null) {
            configureMemberDashboard();
        } else if (SessionManager.isKasir() && SessionManager.getActiveKasir() != null) {
            configureKasirDashboard();
        } else if (SessionManager.isPengelola() && SessionManager.getActiveKasir() != null) {
            configurePengelolaDashboard();
        }
    }

    @FXML
    private void handleToggleTheme() {
        ThemeManager.toggleTheme();
    }

    private void configureMemberDashboard() {
        String namaMember = SessionManager.getActiveMember().getNama();
        if (lblActiveKasir != null) {
            lblActiveKasir.setText("Member: " + namaMember);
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
        setActiveButton(null);

        showWelcomeScreen(
                namaMember,
                "MEMBER",
                "Selamat datang di layanan loyalitas Rock Pizza. Silakan pilih menu di samping untuk menukar poin, melihat riwayat voucher, atau mengecek pesanan Anda.");

        Platform.runLater(() -> preloadViewsSequentially(Arrays.asList(
                () -> openSimpleTab("Tukar Poin", "/resources/tukar_poin.fxml", false, false),
                () -> openSimpleTab("Riwayat Voucher", "/resources/riwayat_voucher.fxml", false, false),
                () -> openRiwayatStrukTab("Riwayat Pesanan", "RIWAYAT_MEMBER", false),
                () -> openSimpleTab("Daftar Menu Restoran", "/resources/daftar_menu.fxml", false, false)), 0));
    }

    private void configureKasirDashboard() {
        String usernameKasir = SessionManager.getActiveKasir().getUsername();
        if (lblActiveKasir != null) {
            lblActiveKasir.setText("Kasir: " + usernameKasir);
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
        setActiveButton(null);

        showWelcomeScreen(
                usernameKasir,
                "KASIR",
                "Selamat datang kembali! Silakan pilih menu di samping untuk mulai mencatat transaksi pelanggan, memantau riwayat struk, atau mendaftarkan member baru.");

        Platform.runLater(() -> {
            CustomerDisplayWindow.open();
            preloadViewsSequentially(Arrays.asList(
                    () -> openSimpleTab("Transaksi Kasir", "/resources/transaksi_kasir.fxml", false, false),
                    () -> openRiwayatStrukTab("Riwayat Struk", "RIWAYAT", false),
                    () -> openSimpleTab("Buat Member Baru", "/resources/buat_member.fxml", false, false),
                    () -> openSimpleTab("Daftar Menu Restoran", "/resources/daftar_menu.fxml", false, false)), 0);
        });
    }

    private void configurePengelolaDashboard() {
        String usernamePengelola = SessionManager.getActiveKasir().getUsername();
        if (lblActiveKasir != null) {
            lblActiveKasir.setText("Pengelola: " + usernamePengelola);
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
        setActiveButton(null);

        showWelcomeScreen(
                usernamePengelola,
                "PENGELOLA",
                "Selamat datang di panel manajemen Rock Pizza. Silakan pilih menu di samping untuk mengelola daftar menu, akun member, akun kasir, voucher, maupun transaksi.");

        Platform.runLater(() -> preloadViewsSequentially(Arrays.asList(
                () -> openSimpleTab("Kelola Menu", "/resources/menu_table.fxml", true, false),
                () -> openPersonTab("Kelola Member", false, false),
                () -> openPersonTab("Kelola Kasir", true, false),
                () -> openSimpleTab("Kelola Voucher", "/resources/kelola_voucher.fxml", true, false),
                () -> openRiwayatStrukTab("Kelola Transaksi", "KELOLA_TRANSAKSI", false)), 0));
    }

    private void showWelcomeScreen(String userName, String roleLabel, String description) {
        if (mainContentPane == null) {
            return;
        }

        StackPane logoCircle = new StackPane();
        logoCircle.setPrefSize(120.0, 120.0);
        logoCircle.setMaxSize(120.0, 120.0);
        logoCircle.getStyleClass().add("logo-circle");

        try (InputStream logoStream = ResourceHelper.openResourceStream("/resources/logo.png")) {
            if (logoStream != null) {
                ImageView logoView = new ImageView(new Image(logoStream));
                logoView.setFitWidth(84.0);
                logoView.setFitHeight(84.0);
                logoView.setPreserveRatio(true);
                logoView.setSmooth(true);
                logoCircle.getChildren().add(logoView);
            } else {
                Label fallbackLogo = new Label("🍕");
                fallbackLogo.setStyle("-fx-font-size: 46px;");
                logoCircle.getChildren().add(fallbackLogo);
            }
        } catch (Exception e) {
            Label fallbackLogo = new Label("🍕");
            fallbackLogo.setStyle("-fx-font-size: 46px;");
            logoCircle.getChildren().add(fallbackLogo);
        }

        Label roleBadge = new Label("ROCK PIZZA  •  " + roleLabel);
        roleBadge.getStyleClass().add("welcome-role-badge");

        String cleanName = (userName != null && !userName.trim().isEmpty()) ? userName.trim() : "Pengguna";
        Label titleLbl = new Label("Selamat Datang, " + cleanName + "!");
        titleLbl.setWrapText(true);
        titleLbl.setTextAlignment(TextAlignment.CENTER);
        titleLbl.getStyleClass().add("welcome-title");

        Separator separator = new Separator();
        separator.setMaxWidth(200.0);

        Label descLbl = new Label(description);
        descLbl.setWrapText(true);
        descLbl.setTextAlignment(TextAlignment.CENTER);
        descLbl.setMaxWidth(460.0);
        descLbl.getStyleClass().add("welcome-subtitle");

        Label hintLbl = new Label("← Pilih menu pada panel sebelah kiri untuk memulai");
        hintLbl.getStyleClass().add("welcome-hint");

        VBox contentBox = new VBox(16.0, logoCircle, roleBadge, titleLbl, separator, descLbl, hintLbl);
        contentBox.setAlignment(Pos.CENTER);
        contentBox.setMaxWidth(560.0);
        contentBox.setMaxHeight(Region.USE_PREF_SIZE);
        contentBox.setPadding(new Insets(24.0));

        StackPane welcomeHost = new StackPane(contentBox);
        welcomeHost.setAlignment(Pos.CENTER);
        welcomeHost.setPadding(new Insets(24.0));
        welcomeHost.getStyleClass().add("app-page");

        registerView("Welcome", welcomeHost, true);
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
                UiHelper.setSingleStyleClass(btn, btn == activeBtn ? "sidebar-btn-active" : "sidebar-btn",
                        "sidebar-btn", "sidebar-btn-active");
            }
        }
    }

    @FXML
    private void handleOpenPerson() {
        setActiveButton(btnPerson);
        if (SessionManager.isKasir()) {
            openSimpleTab("Buat Member Baru", "/resources/buat_member.fxml", false, true);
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
        openSimpleTab("Kelola Menu", "/resources/menu_table.fxml", SessionManager.isPengelola(), true);
    }

    @FXML
    private void handleOpenVoucher() {
        setActiveButton(btnVoucher);
        if (SessionManager.isPengelola()) {
            openSimpleTab("Kelola Voucher", "/resources/kelola_voucher.fxml", true, true);
        } else {
            openSimpleTab("Tukar Poin", "/resources/tukar_poin.fxml", false, true);
        }
    }

    @FXML
    private void handleOpenRiwayatVoucher() {
        setActiveButton(btnRiwayatVoucher);
        openSimpleTab("Riwayat Voucher", "/resources/riwayat_voucher.fxml", false, true);
    }

    @FXML
    private void handleOpenDaftarMenu() {
        setActiveButton(btnDaftarMenu);
        openSimpleTab("Daftar Menu Restoran", "/resources/daftar_menu.fxml", false, true);
    }

    @FXML
    private void handleOpenStruk() {
        setActiveButton(btnStruk);
        openSimpleTab("Transaksi Kasir", "/resources/transaksi_kasir.fxml", false, true);
    }

    @FXML
    private void handleOpenRiwayatStruk() {
        setActiveButton(btnRiwayatStruk);
        if (SessionManager.isPengelola()) {
            openRiwayatStrukTab("Kelola Transaksi", "KELOLA_TRANSAKSI", true);
        } else if (SessionManager.isMember()) {
            openRiwayatStrukTab("Riwayat Pesanan", "RIWAYAT_MEMBER", true);
        } else {
            openRiwayatStrukTab("Riwayat Struk", "RIWAYAT", true);
        }
    }

    private void openRiwayatStrukTab(String title, String mode, boolean selectNow) {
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
            Parent content = ResourceHelper.loadFxml(loader, "/resources/riwayat_struk.fxml");
            RiwayatStrukController controller = loader.getController();
            controller.setViewMode(mode);
            if ("KELOLA_TRANSAKSI".equals(mode)) {
                undoManager.attach(controller);
            }
            registerView(title, content, selectNow);
        } catch (Exception e) {
            handleLoadTabError("RiwayatStrukTab", e);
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
            undoManager.attach(controller);
            registerView(title, content, selectNow);
        } catch (Exception e) {
            handleLoadTabError("PersonTab", e);
        }
    }

    private void openSimpleTab(String title, String fxmlPath, boolean attachUndo, boolean selectNow) {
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
            if (attachUndo && controller instanceof BaseTableController) {
                undoManager.attach((BaseTableController) controller);
            }
            registerView(title, content, selectNow);
        } catch (Exception e) {
            handleLoadTabError(title, e);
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
            VoiceAnnouncementService.clearQueue();
            CustomerDisplayWindow.close();
            PersonDAO.stopLogoutWatchdog();
            Kasir activeKasir = SessionManager.getActiveKasir();
            if (activeKasir != null) {
                personDAO.updateStatusLoginKasir(activeKasir.getUsername(), false);
                activeKasir.setStatusLogin(false);
            }
            SessionManager.clear();

            Stage stage = (Stage) mainContentPane.getScene().getWindow();
            double currentWidth = stage.getScene() != null ? stage.getScene().getWidth() : 1050.0;
            double currentHeight = stage.getScene() != null ? stage.getScene().getHeight() : 680.0;

            FXMLLoader loader = new FXMLLoader();
            Parent root = ResourceHelper.loadFxml(loader, "/resources/login_form.fxml");

            Scene scene = new Scene(root, currentWidth, currentHeight);
            ThemeManager.registerScene(scene);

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