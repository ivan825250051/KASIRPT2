package main.java.controller;

import java.sql.SQLException;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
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
import main.java.model.Person;
import main.java.util.PasswordHelper;
import main.java.util.ResourceHelper;
import main.java.util.ThemeManager;
import main.java.util.UiHelper;
import main.java.view.CustomerDisplayWindow;

public class LoginController {
    private static final String[] ERROR_LABEL_CLASSES = {
            "status-error-label", "status-success-label"
    };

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
    public static Kasir activeKasir;
    public static Pelanggan activeMember;
    public static String activeRole = "";

    private boolean isMemberLogin = false;
    private boolean isRegisterMode = false;
    private static boolean shutdownHookRegistered = false;

    public static Person getActivePerson() {
        return activeKasir != null ? activeKasir : activeMember;
    }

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

        UiHelper.applyMemberIdPrefixFilter(usernameField, () -> isMemberLogin);
        resetPasswordVisibility();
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
        setNodeVisible(loginFormPane, false);
        setNodeVisible(roleSelectionPane, true);
    }

    private void tampilkanFormLogin() {
        clearError();
        clearAllFields();
        resetPasswordVisibility();

        setNodeVisible(roleSelectionPane, false);
        setNodeVisible(loginFormPane, true);

        setNamaMemberFieldsVisible(false);
        setConfirmFieldsVisible(false);
        setPengelolaFieldsVisible(false);

        usernameField.setEditable(true);
        submitButton.setText("Sign In");
        setNodeVisible(registerSwitchBox, true);
        switchLink.setText("Daftar disini!");

        if (isMemberLogin) {
            titleLabel.setText("LOGIN MEMBER");
            identityLabel.setText("ID Member:");
            usernameField.setPromptText("MBR-0001");
            usernameField.setText(UiHelper.MEMBER_PREFIX);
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

    private void setNodeVisible(Node node, boolean visible) {
        if (node != null) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private void setNamaMemberFieldsVisible(boolean visible) {
        setNodeVisible(namaMemberLabel, visible);
        setNodeVisible(namaMemberField, visible);
    }

    private void setConfirmFieldsVisible(boolean visible) {
        setNodeVisible(confirmLabel, visible);
        setNodeVisible(confirmBox, visible);
    }

    private void setPengelolaFieldsVisible(boolean visible) {
        setNodeVisible(pengelolaUserLabel, visible);
        setNodeVisible(pengelolaUserField, visible);
        setNodeVisible(pengelolaPassLabel, visible);
        setNodeVisible(pengelolaPassBox, visible);
    }

    private void resetPasswordVisibility() {
        setPasswordVisible(passwordField, passwordTextField, eyeIconPass, false);
        setPasswordVisible(confirmPasswordField, confirmPasswordTextField, eyeIconConfirm, false);
        setPasswordVisible(pengelolaPassField, pengelolaPassTextField, eyeIconPengelola, false);
    }

    private void setPasswordVisible(PasswordField pf, TextField tf, SVGPath icon, boolean showPlain) {
        if (tf != null && pf != null) {
            setNodeVisible(tf, showPlain);
            setNodeVisible(pf, !showPlain);
        }
        if (icon != null) {
            icon.setContent(showPlain ? UiHelper.EYE_OPEN_ICON : UiHelper.EYE_SLASH_ICON);
        }
    }

    private void clearAllFields() {
        if (usernameField != null) {
            usernameField.setText(isMemberLogin ? UiHelper.MEMBER_PREFIX : "");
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
        String user = usernameField.getText() != null ? usernameField.getText().trim() : "";
        String pass = passwordField.getText() != null ? passwordField.getText().trim() : "";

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
        String confirmPass = confirmPasswordField.getText() != null ? confirmPasswordField.getText().trim() : "";

        if (isMemberLogin) {
            String namaMember = namaMemberField.getText() != null ? namaMemberField.getText().trim() : "";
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

        String pengelolaUser = pengelolaUserField.getText() != null ? pengelolaUserField.getText().trim() : "";
        String pengelolaPass = pengelolaPassField.getText() != null ? pengelolaPassField.getText().trim() : "";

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
                    activeMember = member;
                    activeKasir = null;
                    activeRole = member.getRole();
                    bukaDashboard();
                } else {
                    setError("ID Member atau Password salah!");
                }
            } else {
                Kasir k = personDAO.verifikasiLogin(user, pass);
                if (k != null && k.getStatusLogin()) {
                    activeKasir = k;
                    activeMember = null;
                    activeRole = k.getRole();
                    bukaDashboard();
                } else {
                    setError("Username atau Password salah!");
                }
            }
        } catch (IllegalStateException e) {
            setError(e.getMessage());
        } catch (Exception e) {
            cleanupActiveKasirSession();
            activeMember = null;
            activeRole = "";
            setError("Database Error: " + e.getMessage());
        }
    }

    private void cleanupActiveKasirSession() {
        if (activeKasir != null) {
            try {
                PersonDAO.stopLogoutWatchdog();
                personDAO.updateStatusLoginKasir(activeKasir.getUsername(), false);
                activeKasir = null;
            } catch (Exception ignored) {
            }
        }
    }

    private void registerAutoLogoutHook() {
        if (!shutdownHookRegistered) {
            shutdownHookRegistered = true;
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

        stage.setTitle("Aplikasi Rock Pizza - " + activeRole);
        stage.setScene(scene);
        stage.setMaximized(true);

        stage.setOnCloseRequest(event -> {
            CustomerDisplayWindow.close();
            cleanupActiveKasirSession();
        });

        if (activeKasir != null) {
            PersonDAO.startLogoutWatchdog(activeKasir.getUsername());
        }
    }

    private void clearError() {
        if (errorLabel != null) {
            errorLabel.setText("");
            UiHelper.setSingleStyleClass(errorLabel, null, ERROR_LABEL_CLASSES);
        }
    }

    private void setError(String msg) {
        UiHelper.setSingleStyleClass(errorLabel, "status-error-label", ERROR_LABEL_CLASSES);
        errorLabel.setText(msg);
    }

    private void setSuccess(String msg) {
        UiHelper.setSingleStyleClass(errorLabel, "status-success-label", ERROR_LABEL_CLASSES);
        errorLabel.setText(msg);
    }
}