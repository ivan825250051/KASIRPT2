package main.java.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import main.java.database.BackupCategory;
import main.java.database.PersonDAO;
import main.java.model.Kasir;
import main.java.model.Pelanggan;
import main.java.util.FormatUtil;
import main.java.util.InputFilterUtil;
import main.java.util.PasswordHelper;
import main.java.util.UiComponentFactory;

public class PersonTableController extends BaseTableController implements UndoableTableController<TableRowItem> {
    @FXML
    private VBox memberPane;
    @FXML
    private HBox memberHeaderBar;
    @FXML
    private VBox kasirPane;
    @FXML
    private HBox kasirHeaderBar;

    @FXML
    private TextField searchMemberField;
    @FXML
    private Button btnTambahMember;
    @FXML
    private ScrollPane memberScrollPane;
    @FXML
    private VBox memberListContainer;
    @FXML
    private Label statusMemberLabel;
    @FXML
    private Button btnUpdateMembers;

    @FXML
    private TextField searchKasirField;
    @FXML
    private Button btnTambahKasir;
    @FXML
    private ScrollPane kasirScrollPane;
    @FXML
    private VBox kasirListContainer;
    @FXML
    private Label statusKasirLabel;
    @FXML
    private Button btnUpdateKasir;

    private final PersonDAO personDAO = new PersonDAO();
    private final List<MemberRowItem> memberRowItems = new ArrayList<>();
    private final List<KasirRowItem> kasirRowItems = new ArrayList<>();
    private boolean kasirMode = false;
    private boolean lastUpdateSucceeded = true;

    private static class MemberRowItem implements TableRowItem {
        String originalId;
        String originalNama;
        String originalPass;
        int originalMeja;
        int originalPoin;
        int originalAkumulasi;
        GridPane container;
        TextField idField;
        TextField namaField;
        TextField passwordField;
        TextField noMejaField;
        TextField poinField;

        @Override
        public GridPane getContainer() {
            return container;
        }
    }

    private static class KasirRowItem implements TableRowItem {
        String originalUsername;
        String originalPassword;
        boolean currentStatusLogin;
        GridPane container;
        TextField usernameField;
        TextField passwordField;

        @Override
        public GridPane getContainer() {
            return container;
        }
    }

    @FXML
    public void initialize() {
        addSearchListener(searchMemberField, this::filterMemberRows);
        addSearchListener(searchKasirField, this::filterKasirRows);
    }

    public void setMode(boolean isKasirMode) {
        this.kasirMode = isKasirMode;
        setPaneVisible(memberPane, !isKasirMode);
        setPaneVisible(kasirPane, isKasirMode);
        refreshData();
    }

    @Override
    public boolean isLastUpdateSucceeded() {
        return lastUpdateSucceeded;
    }

    @Override
    public void refreshData() {
        if (kasirMode) {
            refreshKasirList();
        } else {
            refreshMemberList();
        }
    }

    @Override
    protected Scene getActiveScene() {
        if (memberPane != null && memberPane.getScene() != null) {
            return memberPane.getScene();
        }
        return kasirPane != null ? kasirPane.getScene() : null;
    }

    @Override
    public TableRowItem findRowItemByGrid(GridPane targetGrid) {
        MemberRowItem memberItem = findInListByGrid(memberRowItems, TableRowItem::getContainer, targetGrid);
        if (memberItem != null) {
            return memberItem;
        }
        return findInListByGrid(kasirRowItems, TableRowItem::getContainer, targetGrid);
    }

    @Override
    public int indexOfRowItem(TableRowItem rowItem) {
        if (rowItem instanceof MemberRowItem) {
            return memberRowItems.indexOf(rowItem);
        }
        if (rowItem instanceof KasirRowItem) {
            return kasirRowItems.indexOf(rowItem);
        }
        return -1;
    }

    @Override
    public void removeRowItem(TableRowItem rowItem) {
        if (rowItem instanceof MemberRowItem) {
            memberRowItems.remove(rowItem);
        } else if (rowItem instanceof KasirRowItem) {
            kasirRowItems.remove(rowItem);
        }
    }

    @Override
    public void insertRowItem(int index, TableRowItem rowItem) {
        if (rowItem instanceof MemberRowItem && !memberRowItems.contains(rowItem)) {
            int clamped = Math.min(Math.max(0, index), memberRowItems.size());
            memberRowItems.add(clamped, (MemberRowItem) rowItem);
        } else if (rowItem instanceof KasirRowItem && !kasirRowItems.contains(rowItem)) {
            int clamped = Math.min(Math.max(0, index), kasirRowItems.size());
            kasirRowItems.add(clamped, (KasirRowItem) rowItem);
        }
    }

    @Override
    public PengelolaUndoManager.UndoBinding getUndoBinding() {
        if (kasirMode) {
            return new PengelolaUndoManager.UndoBinding(
                    kasirPane, kasirHeaderBar, searchKasirField, kasirListContainer,
                    btnTambahKasir, btnUpdateKasir, BackupCategory.KASIR);
        }
        return new PengelolaUndoManager.UndoBinding(
                memberPane, memberHeaderBar, searchMemberField, memberListContainer,
                btnTambahMember, btnUpdateMembers, BackupCategory.MEMBER);
    }

    @Override
    public PengelolaUndoManager.DeleteItemInfo buildDeleteItemInfo(GridPane targetGrid) {
        TableRowItem found = findRowItemByGrid(targetGrid);
        if (found instanceof MemberRowItem) {
            MemberRowItem row = (MemberRowItem) found;
            String idMember = safeTrim(row.idField.getText());
            String primaryKey = (row.originalId != null && !row.originalId.trim().isEmpty())
                    ? row.originalId.trim()
                    : idMember;
            String namaMember = safeTrim(row.namaField.getText());
            String meja = safeTrim(row.noMejaField.getText());
            String poin = safeTrim(row.poinField.getText());
            String labelNama = !namaMember.isEmpty() ? namaMember : "(Member Baru)";
            String poinFormatted = FormatUtil.formatNumericString(poin);
            String badgeText = "👤  " + labelNama + " (" + idMember + ")"
                    + (!meja.isEmpty() ? "  •  Meja " + meja : "")
                    + (!poinFormatted.isEmpty() ? "  •  " + poinFormatted + " Poin" : "");
            return new PengelolaUndoManager.DeleteItemInfo(
                    primaryKey,
                    "Hapus Akun Member?",
                    badgeText,
                    "Apakah Anda yakin ingin menghapus akun member tersebut?");
        }
        if (found instanceof KasirRowItem) {
            KasirRowItem row = (KasirRowItem) found;
            String username = safeTrim(row.usernameField.getText());
            String primaryKey = (row.originalUsername != null && !row.originalUsername.trim().isEmpty())
                    ? row.originalUsername.trim()
                    : username;
            String labelUser = !username.isEmpty() ? username : "(Kasir Baru)";
            return new PengelolaUndoManager.DeleteItemInfo(
                    primaryKey,
                    "Hapus Akun Kasir?",
                    "🔑  Username Kasir: " + labelUser,
                    "Apakah Anda yakin ingin menghapus akun kasir tersebut?");
        }
        return null;
    }

    @FXML
    private void refreshMemberList() {
        setStatusText(statusMemberLabel, "");
        if (memberListContainer == null) {
            return;
        }
        memberListContainer.getChildren().clear();
        memberRowItems.clear();

        try {
            List<Pelanggan> allMembers = personDAO.getAllMember();
            for (Pelanggan p : allMembers) {
                memberRowItems.add(createMemberRow(p));
            }
            filterMemberRows(searchMemberField != null ? searchMemberField.getText() : "");
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    private void filterMemberRows(String keyword) {
        String lowerKeyword = safeLower(keyword);
        memberListContainer.getChildren().clear();

        for (MemberRowItem row : memberRowItems) {
            String nama = safeLower(row.namaField.getText());
            String id = safeLower(row.idField.getText());
            if (lowerKeyword.isEmpty() || nama.contains(lowerKeyword) || id.contains(lowerKeyword)) {
                memberListContainer.getChildren().add(row.container);
            }
        }
    }

    @FXML
    private void handleTambahBarisMember() {
        setStatusText(statusMemberLabel, "");
        clearSearchIfPresent(searchMemberField);

        MemberRowItem newRow = createMemberRow(null);
        memberRowItems.add(0, newRow);
        memberListContainer.getChildren().add(0, newRow.container);

        memberScrollPane.setVvalue(0.0);
        newRow.namaField.requestFocus();
    }

    private String generateNextMemberId() {
        List<String> existingIds = new ArrayList<>(memberRowItems.size());
        for (MemberRowItem r : memberRowItems) {
            existingIds.add(r.idField.getText());
        }
        return FormatUtil.nextMemberId(existingIds);
    }

    private GridPane createMemberRowGridPane() {
        return createRowCardGrid(
                fixedColumn(105.0, null),
                growingColumn(140.0, 190.0),
                growingColumn(120.0, 150.0),
                fixedColumn(80.0, HPos.CENTER),
                fixedColumn(150.0, HPos.CENTER),
                fixedColumn(150.0, HPos.CENTER),
                fixedColumn(50.0, HPos.CENTER));
    }

    private MemberRowItem createMemberRow(Pelanggan member) {
        MemberRowItem item = new MemberRowItem();
        item.originalId = member != null ? member.getIdPelanggan() : null;
        item.originalNama = member != null ? member.getNama() : "";
        item.originalPass = member != null ? member.getPassword() : "";
        item.originalMeja = member != null ? member.getNoMeja() : 0;
        item.originalPoin = member != null ? member.getPoin() : 0;
        item.originalAkumulasi = member != null ? member.getAkumulasiPoin() : 0;

        GridPane grid = createMemberRowGridPane();
        TextField idField = createReadOnlyTextField("", false);

        TextField namaField = new TextField();
        namaField.setPrefWidth(190.0);
        namaField.setMaxWidth(Double.MAX_VALUE);
        namaField.setPromptText("Nama member");
        namaField.getStyleClass().add("menu-input");

        TextField passwordField = new TextField();
        passwordField.setPrefWidth(150.0);
        passwordField.setMaxWidth(Double.MAX_VALUE);
        passwordField.getStyleClass().add("menu-input");

        TextField noMejaField = new TextField();
        noMejaField.setAlignment(Pos.CENTER);
        noMejaField.setMaxWidth(Double.MAX_VALUE);
        noMejaField.getStyleClass().add("menu-input");
        InputFilterUtil.applyNumericOnlyFilter(noMejaField, 2);

        TextField poinField = new TextField();
        poinField.setMaxWidth(Double.MAX_VALUE);
        poinField.getStyleClass().add("menu-input");
        InputFilterUtil.applyNumericOnlyFilter(poinField, 9);

        TextField akumulasiField = createReadOnlyTextField("", true);

        if (member != null) {
            idField.setText(member.getIdPelanggan());
            namaField.setText(member.getNama());
            passwordField.clear();
            passwordField.setPromptText("Kosongkan jika tidak diubah");
            noMejaField.setText(
                    member.getNoMeja() > 0 && member.getNoMeja() <= 99 ? String.valueOf(member.getNoMeja()) : "");
            poinField.setText(String.valueOf(member.getPoin()));
            akumulasiField.setText(String.valueOf(member.getAkumulasiPoin()));
        } else {
            idField.setText(generateNextMemberId());
            passwordField.clear();
            passwordField.setPromptText("Password member baru");
            noMejaField.clear();
            poinField.clear();
            akumulasiField.setText("0");
        }

        HBox poinStepperBox = UiComponentFactory.createNumberStepper(poinField, 1, 0, true);
        Button deleteBtn = UiComponentFactory.createTrashButton(() -> handleDeleteMemberRow(item));

        centerVertically(idField, namaField, passwordField, noMejaField, poinStepperBox, akumulasiField, deleteBtn);

        grid.add(idField, 0, 0);
        grid.add(namaField, 1, 0);
        grid.add(passwordField, 2, 0);
        grid.add(noMejaField, 3, 0);
        grid.add(poinStepperBox, 4, 0);
        grid.add(akumulasiField, 5, 0);
        grid.add(deleteBtn, 6, 0);

        item.container = grid;
        item.idField = idField;
        item.namaField = namaField;
        item.passwordField = passwordField;
        item.noMejaField = noMejaField;
        item.poinField = poinField;
        return item;
    }

    private void handleDeleteMemberRow(MemberRowItem item) {
        if (item.originalId != null && !item.originalId.trim().isEmpty()) {
            try {
                personDAO.deleteMember(item.originalId);
                setStatusText(statusMemberLabel, "Member " + item.originalId + " berhasil dihapus");
            } catch (SQLException e) {
                showAlert("Gagal Menghapus", e.getMessage());
                return;
            }
        }
        memberRowItems.remove(item);
        memberListContainer.getChildren().remove(item.container);
    }

    @FXML
    private void handleUpdateAllMembers() {
        lastUpdateSucceeded = false;
        setStatusText(statusMemberLabel, "");
        List<Pelanggan> validatedMembers = new ArrayList<>();

        for (MemberRowItem row : memberRowItems) {
            String id = safeTrim(row.idField.getText());
            String nama = safeTrim(row.namaField.getText());
            String pass = safeTrim(row.passwordField.getText());
            String mejaText = safeTrim(row.noMejaField.getText());
            String poinText = safeTrim(row.poinField.getText());

            if (nama.isEmpty()) {
                showAlert("Data Belum Lengkap", "Nama Member pada ID " + id + " wajib diisi!");
                row.namaField.requestFocus();
                return;
            }

            boolean isNewMember = (row.originalId == null || row.originalId.isEmpty());
            if (isNewMember && pass.isEmpty()) {
                showAlert("Data Belum Lengkap", "Password pada member baru " + id + " (" + nama + ") wajib diisi!");
                row.passwordField.requestFocus();
                return;
            }

            int meja = 0;
            if (!mejaText.isEmpty()) {
                try {
                    meja = Integer.parseInt(mejaText);
                    if (meja < 1 || meja > 99) {
                        showAlert("No Meja Tidak Valid",
                                "No Meja pada member " + id + " (" + nama
                                        + ") harus antara 1 sampai 99 (atau kosongkan untuk Takeaway)!");
                        row.noMejaField.requestFocus();
                        return;
                    }
                } catch (NumberFormatException e) {
                    showAlert("No Meja Tidak Valid",
                            "No Meja pada member " + id + " (" + nama
                                    + ") harus berupa angka bulat 1 sampai 99 (atau kosongkan untuk Takeaway)!");
                    row.noMejaField.requestFocus();
                    return;
                }
            }

            if (poinText.isEmpty()) {
                showAlert("Data Belum Lengkap", "Poin Aktif pada member " + id + " (" + nama + ") wajib diisi!");
                row.poinField.requestFocus();
                return;
            }

            int poin;
            try {
                poin = Integer.parseInt(poinText);
                if (poin < 0) {
                    showAlert("Data Tidak Valid",
                            "Poin Aktif pada member " + id + " (" + nama + ") tidak boleh bernilai negatif!");
                    row.poinField.requestFocus();
                    return;
                }
            } catch (NumberFormatException e) {
                showAlert("Data Tidak Valid",
                        "Poin Aktif pada member " + id + " (" + nama + ") harus berupa angka bulat!");
                row.poinField.requestFocus();
                return;
            }

            int selisihPoin = poin - row.originalPoin;
            int akumulasiBaru = row.originalAkumulasi + Math.max(0, selisihPoin);
            String finalPass = pass.isEmpty() ? row.originalPass : PasswordHelper.hashIfNeeded(pass);

            validatedMembers.add(new Pelanggan(id, nama, finalPass, meja, poin, akumulasiBaru));
        }

        List<Pelanggan> toInsert = new ArrayList<>();
        List<PersonDAO.MemberUpdateEntry> toUpdate = new ArrayList<>();

        for (int i = 0; i < memberRowItems.size(); i++) {
            MemberRowItem row = memberRowItems.get(i);
            Pelanggan pObj = validatedMembers.get(i);

            if (row.originalId == null || row.originalId.isEmpty()) {
                toInsert.add(pObj);
            } else {
                boolean changed = !pObj.getIdPelanggan().equals(row.originalId)
                        || !pObj.getNama().equals(row.originalNama)
                        || !pObj.getPassword().equals(row.originalPass)
                        || pObj.getNoMeja() != row.originalMeja
                        || pObj.getPoin() != row.originalPoin;
                if (changed) {
                    toUpdate.add(new PersonDAO.MemberUpdateEntry(pObj, row.originalId));
                }
            }
        }

        int updatedCount = toInsert.size() + toUpdate.size();
        try {
            if (updatedCount > 0) {
                personDAO.saveAndUpdateMembers(toInsert, toUpdate);
                lastUpdateSucceeded = true;
                refreshMemberList();
                setStatusText(statusMemberLabel,
                        "Perubahan berhasil disimpan (" + updatedCount + " baris diperbarui)!");
            } else {
                lastUpdateSucceeded = true;
                setStatusText(statusMemberLabel, "Tidak ada perubahan data member yang perlu disimpan");
            }
        } catch (SQLException e) {
            showAlert("Gagal Menyimpan Perubahan", e.getMessage());
        }
    }

    @FXML
    private void refreshKasirList() {
        setStatusText(statusKasirLabel, "");
        if (kasirListContainer == null) {
            return;
        }
        kasirListContainer.getChildren().clear();
        kasirRowItems.clear();

        try {
            List<Kasir> allKasir = personDAO.getAllKasir();
            for (Kasir k : allKasir) {
                kasirRowItems.add(createKasirRow(k));
            }
            filterKasirRows(searchKasirField != null ? searchKasirField.getText() : "");
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    private void filterKasirRows(String keyword) {
        String lowerKeyword = safeLower(keyword);
        kasirListContainer.getChildren().clear();

        for (KasirRowItem row : kasirRowItems) {
            String username = safeLower(row.usernameField.getText());
            if (lowerKeyword.isEmpty() || username.contains(lowerKeyword)) {
                kasirListContainer.getChildren().add(row.container);
            }
        }
    }

    @FXML
    private void handleTambahBarisKasir() {
        setStatusText(statusKasirLabel, "");
        clearSearchIfPresent(searchKasirField);

        KasirRowItem newRow = createKasirRow(null);
        kasirRowItems.add(0, newRow);
        kasirListContainer.getChildren().add(0, newRow.container);

        kasirScrollPane.setVvalue(0.0);
        newRow.usernameField.requestFocus();
    }

    private GridPane createKasirRowGridPane() {
        return createRowCardGrid(
                growingColumn(180.0, 260.0),
                growingColumn(180.0, 260.0),
                fixedColumn(130.0, HPos.CENTER),
                fixedColumn(50.0, HPos.CENTER));
    }

    private KasirRowItem createKasirRow(Kasir kasir) {
        KasirRowItem item = new KasirRowItem();
        item.originalUsername = kasir != null ? kasir.getUsername() : null;
        item.originalPassword = kasir != null ? kasir.getPassword() : "";
        item.currentStatusLogin = kasir != null && kasir.getStatusLogin();

        GridPane grid = createKasirRowGridPane();

        TextField usernameField = new TextField();
        usernameField.setPrefWidth(260.0);
        usernameField.setMaxWidth(Double.MAX_VALUE);
        usernameField.setPromptText("Username kasir");
        usernameField.getStyleClass().add("menu-input");

        TextField passwordField = new TextField();
        passwordField.setPrefWidth(260.0);
        passwordField.setMaxWidth(Double.MAX_VALUE);
        passwordField.getStyleClass().add("menu-input");

        TextField statusField = createReadOnlyTextField("", true);

        if (kasir != null) {
            usernameField.setText(kasir.getUsername());
            passwordField.clear();
            passwordField.setPromptText("Kosongkan jika tidak diubah");
            boolean isOnline = kasir.getStatusLogin();
            statusField.setText(isOnline ? "Online" : "Offline");
            if (isOnline) {
                UiComponentFactory.setSingleStyleClass(statusField, "badge-success", "menu-id-readonly",
                        "badge-success");
            }
        } else {
            usernameField.clear();
            passwordField.clear();
            passwordField.setPromptText("Password kasir baru");
            statusField.setText("Offline");
        }

        Button deleteBtn = UiComponentFactory.createTrashButton(() -> handleDeleteKasirRow(item));
        centerVertically(usernameField, passwordField, statusField, deleteBtn);

        grid.add(usernameField, 0, 0);
        grid.add(passwordField, 1, 0);
        grid.add(statusField, 2, 0);
        grid.add(deleteBtn, 3, 0);

        item.container = grid;
        item.usernameField = usernameField;
        item.passwordField = passwordField;
        return item;
    }

    private void handleDeleteKasirRow(KasirRowItem item) {
        if (item.originalUsername != null && !item.originalUsername.trim().isEmpty()) {
            try {
                personDAO.deleteKasir(item.originalUsername);
                setStatusText(statusKasirLabel, "Kasir " + item.originalUsername + " berhasil dihapus");
            } catch (SQLException e) {
                showAlert("Gagal Menghapus", e.getMessage());
                return;
            }
        }
        kasirRowItems.remove(item);
        kasirListContainer.getChildren().remove(item.container);
    }

    @FXML
    private void handleUpdateAllKasir() {
        lastUpdateSucceeded = false;
        setStatusText(statusKasirLabel, "");
        List<Kasir> validatedKasir = new ArrayList<>();
        Set<String> usernameSet = new HashSet<>();

        for (KasirRowItem row : kasirRowItems) {
            String user = safeTrim(row.usernameField.getText());
            String pass = safeTrim(row.passwordField.getText());

            if (user.isEmpty()) {
                showAlert("Data Belum Lengkap", "Semua baris wajib memiliki Username Kasir!");
                row.usernameField.requestFocus();
                return;
            }

            boolean isNewKasir = (row.originalUsername == null || row.originalUsername.isEmpty());
            if (isNewKasir && pass.isEmpty()) {
                showAlert("Data Belum Lengkap", "Password untuk kasir baru '" + user + "' wajib diisi!");
                row.passwordField.requestFocus();
                return;
            }

            String lowerUser = user.toLowerCase();
            if (usernameSet.contains(lowerUser)) {
                showAlert("Username Duplikat", "Username kasir '" + user + "' tidak boleh kembar!");
                row.usernameField.requestFocus();
                return;
            }
            usernameSet.add(lowerUser);

            String finalPass = pass.isEmpty() ? row.originalPassword : PasswordHelper.hashIfNeeded(pass);
            validatedKasir.add(new Kasir(user, finalPass, row.currentStatusLogin, false));
        }

        List<Kasir> toInsert = new ArrayList<>();
        List<PersonDAO.KasirUpdateEntry> toUpdate = new ArrayList<>();

        for (int i = 0; i < kasirRowItems.size(); i++) {
            KasirRowItem row = kasirRowItems.get(i);
            Kasir kObj = validatedKasir.get(i);

            if (row.originalUsername == null || row.originalUsername.isEmpty()) {
                toInsert.add(kObj);
            } else {
                boolean changed = !kObj.getUsername().equals(row.originalUsername)
                        || !kObj.getPassword().equals(row.originalPassword);
                if (changed) {
                    toUpdate.add(new PersonDAO.KasirUpdateEntry(kObj, row.originalUsername));
                }
            }
        }

        int updatedCount = toInsert.size() + toUpdate.size();
        try {
            if (updatedCount > 0) {
                personDAO.saveAndUpdateKasir(toInsert, toUpdate);
                lastUpdateSucceeded = true;
                refreshKasirList();
                setStatusText(statusKasirLabel,
                        "Perubahan berhasil disimpan (" + updatedCount + " baris diperbarui)!");
            } else {
                lastUpdateSucceeded = true;
                setStatusText(statusKasirLabel, "Tidak ada perubahan data kasir yang perlu disimpan");
            }
        } catch (SQLException e) {
            showAlert("Gagal Menyimpan Perubahan", e.getMessage());
        }
    }
}