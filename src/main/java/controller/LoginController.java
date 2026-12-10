package main.java.controller;

import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;
import main.java.database.PersonDAO;
import main.java.model.Kasir;
import main.java.model.Pelanggan;
import main.java.util.FormatUtil;
import main.java.util.IconPaths;
import main.java.util.InputFilterUtil;
import main.java.util.PasswordHelper;
import main.java.util.ResourceHelper;
import main.java.util.SessionManager;
import main.java.util.ThemeManager;
import main.java.util.UiComponentFactory;
import main.java.view.CustomerDisplayWindow;

public class LoginController extends BaseController {
    private static final String[] ERROR_LABEL_CLASSES = {
            "status-error-label", "status-success-label"
    };
    private static final AtomicBoolean SHUTDOWN_HOOK_REGISTERED = new AtomicBoolean(false);

    @FXML
    private Button themeToggleButton;
    @FXML
    private VBox roleSelectionPane;
    @FXML
    private VBox loginFormPane;

    @FXML
    private Label titleLabel;
    @FXML
    private Label identityLabel;
    @FXML
    private TextField usernameField;

    @FXML
    private Label namaMemberLabel;
    @FXML
    private TextField namaMemberField;

    @FXML
    private PasswordField passwordField;
    @FXML
    private TextField passwordTextField;
    @FXML
    private SVGPath eyeIconPass;

    @FXML
    private Label confirmLabel;
    @FXML
    private HBox confirmBox;
    @FXML
    private PasswordField confirmPasswordField;
    @FXML
    private TextField confirmPasswordTextField;
    @FXML
    private SVGPath eyeIconConfirm;

    @FXML
    private Label pengelolaUserLabel;
    @FXML
    private TextField pengelolaUserField;
    @FXML
    private Label pengelolaPassLabel;
    @FXML
    private HBox pengelolaPassBox;
    @FXML
    private PasswordField pengelolaPassField;
    @FXML
    private TextField pengelolaPassTextField;
    @FXML
    private SVGPath eyeIconPengelola;

    @FXML
    private Button submitButton;
    @FXML
    private HBox registerSwitchBox;
    @FXML
    private Label switchTextLabel;
    @FXML
    private Hyperlink switchLink;
    @FXML
    private Label errorLabel;

    private final PersonDAO personDAO = new PersonDAO();

    private boolean isMemberLogin = false;
    private boolean isRegisterMode = false;

    @FXML
    public void initialize() {
        ThemeManager.syncToggleButton(themeToggleButton);

        bindPasswordPair(passwordField, passwordTextField);
        bindPasswordPair(confirmPasswordField, confirmPasswordTextField);
        bindPasswordPair(pengelolaPassField, pengelolaPassTextField);

        if (submitButton != null) {
            submitButton.setDefaultButton(true);
        }

        if (loginFormPane != null) {
            loginFormPane.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                if (event.getCode() == KeyCode.ENTER) {
                    event.consume();
                    handleLogin();
                }
            });
        }

        InputFilterUtil.applyMemberIdPrefixFilter(usernameField, () -> isMemberLogin);
        resetPasswordVisibility();
    }

    @Override
    protected Scene getActiveScene() {
        if (usernameField != null && usernameField.getScene() != null) {
            return usernameField.getScene();
        }
        return roleSelectionPane != null ? roleSelectionPane.getScene() : null;
    }

    @FXML
    private void handleToggleTheme() {
        ThemeManager.toggleTheme();
    }

    private void bindPasswordPair(PasswordField pf, TextField tf) {
        if (pf != null && tf != null) {
            tf.textProperty().bindBidirectional(pf.textProperty());
        }
    }

    @FXML
    private void handlePilihMember() {
        isMemberLogin = true;
        isRegisterMode = false;
        tampilkanFormLogin();
    }

    @FXML
    private void handlePilihKasir() {
        isMemberLogin = false;
        isRegisterMode = false;
        tampilkanFormLogin();
    }

    @FXML
    private void handleBack() {
        if (isRegisterMode) {
            isRegisterMode = false;
            tampilkanFormLogin();
            return;
        }
        isMemberLogin = false;
        clearError();
        clearAllFields();
        resetPasswordVisibility();
        setPaneVisible(loginFormPane, false);
        setPaneVisible(roleSelectionPane, true);
    }

    private void tampilkanFormLogin() {
        clearError();
        clearAllFields();
        resetPasswordVisibility();

        setPaneVisible(roleSelectionPane, false);
        setPaneVisible(loginFormPane, true);

        setNamaMemberFieldsVisible(false);
        setConfirmFieldsVisible(false);
        setPengelolaFieldsVisible(false);

        usernameField.setEditable(true);
        submitButton.setText("Sign In");
        setPaneVisible(registerSwitchBox, true);
        switchLink.setText("Daftar disini!");

        if (isMemberLogin) {
            titleLabel.setText("LOGIN MEMBER");
            identityLabel.setText("ID Member:");
            usernameField.setPromptText("MBR-0001");
            usernameField.setText(FormatUtil.MEMBER_PREFIX);
            switchTextLabel.setText("Belum terdaftar sebagai member?");
            Platform.runLater(() -> {
                usernameField.requestFocus();
                usernameField.positionCaret(usernameField.getText().length());
            });
        } else {
            titleLabel.setText("LOGIN KASIR");
            identityLabel.setText("Username:");
            usernameField.setPromptText("Masukkan username");
            switchTextLabel.setText("Belum terdaftar sebagai kasir?");
            Platform.runLater(() -> usernameField.requestFocus());
        }
    }

    @FXML
    private void handleToggleMode() {
        isRegisterMode = !isRegisterMode;
        if (!isRegisterMode) {
            tampilkanFormLogin();
            return;
        }

        clearError();
        clearAllFields();
        resetPasswordVisibility();

        submitButton.setText("Daftar Sekarang");
        switchLink.setText("Login disini!");
        setConfirmFieldsVisible(true);

        if (isMemberLogin) {
            titleLabel.setText("DAFTAR MEMBER BARU");
            identityLabel.setText("ID Member:");
            setNamaMemberFieldsVisible(true);
            setPengelolaFieldsVisible(false);
            switchTextLabel.setText("Sudah terdaftar sebagai member?");
            try {
                usernameField.setText(personDAO.generateMemberId());
            } catch (SQLException e) {
                usernameField.setText("MBR-0001");
            }
            usernameField.setEditable(false);
            Platform.runLater(() -> namaMemberField.requestFocus());
        } else {
            titleLabel.setText("DAFTAR KASIR BARU");
            identityLabel.setText("Nama Kasir:");
            usernameField.setPromptText("Username kasir baru");
            usernameField.setEditable(true);
            setNamaMemberFieldsVisible(false);
            setPengelolaFieldsVisible(true);
            switchTextLabel.setText("Sudah terdaftar sebagai kasir?");
            Platform.runLater(() -> usernameField.requestFocus());
        }
    }

    private void setNamaMemberFieldsVisible(boolean visible) {
        setPaneVisible(namaMemberLabel, visible);
        setPaneVisible(namaMemberField, visible);
    }

    private void setConfirmFieldsVisible(boolean visible) {
        setPaneVisible(confirmLabel, visible);
        setPaneVisible(confirmBox, visible);
    }

    private void setPengelolaFieldsVisible(boolean visible) {
        setPaneVisible(pengelolaUserLabel, visible);
        setPaneVisible(pengelolaUserField, visible);
        setPaneVisible(pengelolaPassLabel, visible);
        setPaneVisible(pengelolaPassBox, visible);
    }

    private void resetPasswordVisibility() {
        setPasswordVisible(passwordField, passwordTextField, eyeIconPass, false);
        setPasswordVisible(confirmPasswordField, confirmPasswordTextField, eyeIconConfirm, false);
        setPasswordVisible(pengelolaPassField, pengelolaPassTextField, eyeIconPengelola, false);
    }

    private void setPasswordVisible(PasswordField pf, TextField tf, SVGPath icon, boolean showPlain) {
        if (tf != null && pf != null) {
            setPaneVisible(tf, showPlain);
            setPaneVisible(pf, !showPlain);
        }
        if (icon != null) {
            icon.setContent(showPlain ? IconPaths.EYE_OPEN_ICON : IconPaths.EYE_SLASH_ICON);
        }
    }

    private void clearAllFields() {
        if (usernameField != null) {
            usernameField.setText(isMemberLogin ? FormatUtil.MEMBER_PREFIX : "");
        }
        if (namaMemberField != null) {
            namaMemberField.clear();
        }
        if (passwordField != null) {
            passwordField.clear();
        }
        if (confirmPasswordField != null) {
            confirmPasswordField.clear();
        }
        if (pengelolaUserField != null) {
            pengelolaUserField.clear();
        }
        if (pengelolaPassField != null) {
            pengelolaPassField.clear();
        }
    }

    @FXML
    private void togglePasswordVisibility() {
        setPasswordVisible(passwordField, passwordTextField, eyeIconPass, !passwordTextField.isVisible());
    }

    @FXML
    private void toggleConfirmVisibility() {
        setPasswordVisible(confirmPasswordField, confirmPasswordTextField, eyeIconConfirm,
                !confirmPasswordTextField.isVisible());
    }

    @FXML
    private void togglePengelolaPassVisibility() {
        setPasswordVisible(pengelolaPassField, pengelolaPassTextField, eyeIconPengelola,
                !pengelolaPassTextField.isVisible());
    }

    @FXML
    private void handleLogin() {
        String user = safeTrim(usernameField.getText());
        String pass = safeTrim(passwordField.getText());

        if (isMemberLogin && !user.matches("MBR-\\d{4}")) {
            setError("Masukkan 4 angka ID Member setelah MBR- (contoh: MBR-0001)!");
            usernameField.requestFocus();
            usernameField.positionCaret(user.length());
            return;
        }

        if (user.isEmpty() || pass.isEmpty()) {
            setError("ID/Username dan Password wajib diisi!");
            return;
        }

        if (isRegisterMode) {
            handleRegister(user, pass);
            return;
        }

        handleAuthenticate(user, pass);
    }

    private void handleRegister(String user, String pass) {
        String confirmPass = safeTrim(confirmPasswordField.getText());

        if (isMemberLogin) {
            String namaMember = safeTrim(namaMemberField.getText());
            if (namaMember.isEmpty() || confirmPass.isEmpty()) {
                setError("Nama Member dan Konfirmasi Password wajib diisi!");
                return;
            }
            if (!pass.equals(confirmPass)) {
                setError("Konfirmasi password member tidak cocok!");
                return;
            }
            try {
                String hashedPass = PasswordHelper.hash(pass);
                Pelanggan memberBaru = new Pelanggan(user, namaMember, hashedPass, 0, 0, 0);
                personDAO.saveMember(memberBaru);

                isRegisterMode = false;
                tampilkanFormLogin();
                usernameField.setText(user);
                setSuccess("Member berhasil terdaftar dengan ID: " + user + "! Silakan Sign In");
            } catch (SQLException e) {
                if ("23505".equals(e.getSQLState())) {
                    setError("Gagal daftar: ID Member sudah terdaftar!");
                } else {
                    setError("Database Error: " + e.getMessage());
                }
            }
            return;
        }

        String pengelolaUser = safeTrim(pengelolaUserField.getText());
        String pengelolaPass = safeTrim(pengelolaPassField.getText());

        if (confirmPass.isEmpty() || pengelolaUser.isEmpty() || pengelolaPass.isEmpty()) {
            setError("Semua kolom termasuk otorisasi Pengelola wajib diisi!");
            return;
        }
        if (!pass.equals(confirmPass)) {
            setError("Konfirmasi password kasir tidak cocok!");
            return;
        }

        try {
            if (!personDAO.verifikasiPengelola(pengelolaUser, pengelolaPass)) {
                setError("Otorisasi ditolak: Username atau Password Pengelola salah!");
                return;
            }

            String hashedPass = PasswordHelper.hash(pass);
            personDAO.saveKasir(new Kasir(user, hashedPass, false, false));

            isRegisterMode = false;
            tampilkanFormLogin();
            usernameField.setText(user);
            setSuccess("Kasir berhasil didaftarkan! Silakan Sign In");
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                setError("Gagal daftar: Username kasir sudah terdaftar!");
            } else {
                setError("Database Error: " + e.getMessage());
            }
        }
    }

    private void handleAuthenticate(String user, String pass) {
        try {
            if (isMemberLogin) {
                Pelanggan member = personDAO.verifikasiLoginMember(user, pass);
                if (member != null) {
                    SessionManager.loginMember(member);
                    bukaDashboard();
                } else {
                    setError("ID Member atau Password salah!");
                }
            } else {
                Kasir k = personDAO.verifikasiLogin(user, pass);
                if (k != null && k.getStatusLogin()) {
                    SessionManager.loginKasir(k);
                    bukaDashboard();
                } else {
                    setError("Username atau Password salah!");
                }
            }
        } catch (IllegalStateException e) {
            setError(e.getMessage());
        } catch (Exception e) {
            cleanupActiveKasirSession();
            SessionManager.clear();
            setError("Database Error: " + e.getMessage());
        }
    }

    private void cleanupActiveKasirSession() {
        Kasir activeKasir = SessionManager.getActiveKasir();
        if (activeKasir != null) {
            try {
                PersonDAO.stopLogoutWatchdog();
                personDAO.updateStatusLoginKasir(activeKasir.getUsername(), false);
                SessionManager.clear();
            } catch (Exception ignored) {
            }
        }
    }

    private void registerAutoLogoutHook() {
        if (SHUTDOWN_HOOK_REGISTERED.compareAndSet(false, true)) {
            Runtime.getRuntime().addShutdownHook(new Thread(this::cleanupActiveKasirSession));
        }
    }

    private void bukaDashboard() throws Exception {
        registerAutoLogoutHook();

        FXMLLoader loader = new FXMLLoader();
        Parent root = ResourceHelper.loadFxml(loader, "/resources/main_window.fxml");
        Stage stage = (Stage) usernameField.getScene().getWindow();

        double currentWidth = stage.getScene() != null ? stage.getScene().getWidth() : 960.0;
        double currentHeight = stage.getScene() != null ? stage.getScene().getHeight() : 600.0;

        Scene scene = new Scene(root, currentWidth, currentHeight);
        ThemeManager.registerScene(scene);

        stage.setTitle("Aplikasi Rock Pizza - " + SessionManager.getActiveRole());
        stage.setScene(scene);
        stage.setMaximized(true);

        stage.setOnCloseRequest(event -> {
            CustomerDisplayWindow.close();
            cleanupActiveKasirSession();
        });

        Kasir activeKasir = SessionManager.getActiveKasir();
        if (activeKasir != null) {
            PersonDAO.startLogoutWatchdog(activeKasir.getUsername());
        }
    }

    private void clearError() {
        if (errorLabel != null) {
            errorLabel.setText("");
            UiComponentFactory.setSingleStyleClass(errorLabel, null, ERROR_LABEL_CLASSES);
        }
    }

    private void setError(String msg) {
        UiComponentFactory.setSingleStyleClass(errorLabel, "status-error-label", ERROR_LABEL_CLASSES);
        errorLabel.setText(msg);
    }

    private void setSuccess(String msg) {
        UiComponentFactory.setSingleStyleClass(errorLabel, "status-success-label", ERROR_LABEL_CLASSES);
        errorLabel.setText(msg);
    }
}