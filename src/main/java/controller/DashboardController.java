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
import javafx.scene.control.Separator;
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
import main.java.util.UiComponentFactory;
import main.java.util.VoiceAnnouncementService;
import main.java.view.CustomerDisplayWindow;

public class DashboardController extends BaseController {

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

    @Override
    protected Scene getActiveScene() {
        return mainContentPane != null ? mainContentPane.getScene() : null;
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
            setPaneVisible(btnRiwayatStruk, true);
            moveButtonAfter(btnRiwayatStruk, btnRiwayatVoucher);
        }

        setPaneVisible(btnStruk, false);
        setPaneVisible(btnMenu, false);
        setPaneVisible(btnPerson, false);
        setPaneVisible(btnKasir, false);
        setActiveButton(null);

        showWelcomeScreen(
                namaMember,
                "MEMBER",
                "Selamat datang di layanan loyalitas Rock Pizza. Silakan pilih menu di samping untuk menukar poin, melihat riwayat voucher, atau mengecek pesanan Anda.");

        Platform.runLater(() -> preloadViewsSequentially(Arrays.asList(
                () -> openSimpleTab("Tukar Poin", "/resources/tukar_poin.fxml", false, false),
                () -> openSimpleTab("Riwayat Voucher", "/resources/riwayat_voucher.fxml", false, false),
                () -> openRiwayatStrukTab("Riwayat Pesanan", RiwayatViewMode.MEMBER_RIWAYAT, false),
                () -> openSimpleTab("Daftar Menu Restoran", "/resources/daftar_menu.fxml", false, false)), 0));
    }

    private void configureKasirDashboard() {
        String usernameKasir = SessionManager.getActiveKasir().getUsername();
        if (lblActiveKasir != null) {
            lblActiveKasir.setText("Kasir: " + usernameKasir);
        }
        if (btnRiwayatStruk != null) {
            btnRiwayatStruk.setText("Riwayat Struk");
            setPaneVisible(btnRiwayatStruk, true);
        }
        if (btnPerson != null) {
            btnPerson.setText("Buat Member");
            setPaneVisible(btnPerson, true);
        }
        if (btnDaftarMenu != null) {
            btnDaftarMenu.setText("Daftar Menu");
            setPaneVisible(btnDaftarMenu, true);
        }

        setPaneVisible(btnMenu, false);
        setPaneVisible(btnKasir, false);
        setPaneVisible(btnVoucher, false);
        setPaneVisible(btnRiwayatVoucher, false);
        setActiveButton(null);

        showWelcomeScreen(
                usernameKasir,
                "KASIR",
                "Selamat datang kembali! Silakan pilih menu di samping untuk mulai mencatat transaksi pelanggan, memantau riwayat struk, atau mendaftarkan member baru.");

        Platform.runLater(() -> {
            CustomerDisplayWindow.open();
            preloadViewsSequentially(Arrays.asList(
                    () -> openSimpleTab("Transaksi Kasir", "/resources/transaksi_kasir.fxml", false, false),
                    () -> openRiwayatStrukTab("Riwayat Struk", RiwayatViewMode.KASIR_RIWAYAT, false),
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
            setPaneVisible(btnRiwayatStruk, true);
            moveButtonAfter(btnRiwayatStruk, btnVoucher);
        }

        setPaneVisible(btnStruk, false);
        setPaneVisible(btnRiwayatVoucher, false);
        setPaneVisible(btnDaftarMenu, false);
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
                () -> openRiwayatStrukTab("Kelola Transaksi", RiwayatViewMode.KELOLA_TRANSAKSI, false)), 0));
    }

    private void showWelcomeScreen(String userName, String roleLabel, String description) {
        if (mainContentPane == null) {
            return;
        }

        StackPane logoCircle = UiComponentFactory.createLogoCircle(120.0, 84.0, 46);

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
        setPaneVisible(content, false);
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
            setPaneVisible(child, child == target);
        }
        target.toFront();
    }

    private void setActiveButton(Button activeBtn) {
        Button[] buttons = { btnStruk, btnRiwayatStruk, btnMenu, btnPerson, btnKasir, btnVoucher, btnRiwayatVoucher,
                btnDaftarMenu };
        for (Button btn : buttons) {
            if (btn != null) {
                UiComponentFactory.setSingleStyleClass(btn, btn == activeBtn ? "sidebar-btn-active" : "sidebar-btn",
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
            openRiwayatStrukTab("Kelola Transaksi", RiwayatViewMode.KELOLA_TRANSAKSI, true);
        } else if (SessionManager.isMember()) {
            openRiwayatStrukTab("Riwayat Pesanan", RiwayatViewMode.MEMBER_RIWAYAT, true);
        } else {
            openRiwayatStrukTab("Riwayat Struk", RiwayatViewMode.KASIR_RIWAYAT, true);
        }
    }

    private void openRiwayatStrukTab(String title, RiwayatViewMode mode, boolean selectNow) {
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
            if (mode == RiwayatViewMode.KELOLA_TRANSAKSI) {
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
            if (attachUndo && controller instanceof UndoableTableController<?>) {
                undoManager.attach((UndoableTableController<?>) controller);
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
}