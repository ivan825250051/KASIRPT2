package main.java.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import main.java.database.MenuDAO;
import main.java.model.Menu;
import main.java.model.MenuPaket;
import main.java.model.MenuSatuan;
import main.java.util.UiHelper;

public class MenuTableController extends BaseTableController {
    private static final ObservableList<String> KATEGORI_LIST = FXCollections.observableArrayList(
            "Pizza", "PastaAndRice", "Snack", "Drink", "Lainnya");

    @FXML
    private VBox rootPane;
    @FXML
    private HBox topHeaderBar;
    @FXML
    private TextField searchField;
    @FXML
    private Button btnTambahMenu;
    @FXML
    private ScrollPane menuScrollPane;
    @FXML
    private VBox menuListContainer;
    @FXML
    private Label statusInfoLabel;
    @FXML
    private Button btnUpdateAll;

    private final MenuDAO menuDAO = new MenuDAO();
    private final List<MenuRowItem> rowItems = new ArrayList<>();
    private final ObservableList<String> satuanOptions = FXCollections.observableArrayList();

    private static class MenuRowItem {
        String originalId;
        String originalNama;
        float originalHarga;
        String originalDeskripsi;
        String originalSpesifik;
        boolean originalStatus;
        GridPane container;
        ComboBox<String> tipeBox;
        TextField idField;
        TextField namaField;
        TextField hargaField;
        TextField deskripsiField;
        ComboBox<String> kategoriBox;
        VBox paketItemsContainer;
        final List<ComboBox<String>> paketItemCombos = new ArrayList<>();
        CheckBox statusCheck;
    }

    @FXML
    public void initialize() {
        addSearchListener(searchField, this::filterRows);
        refreshList();
    }

    @Override
    public void refreshData() {
        refreshList();
    }

    @Override
    protected Scene getActiveScene() {
        if (menuListContainer != null && menuListContainer.getScene() != null) {
            return menuListContainer.getScene();
        }
        return menuScrollPane != null ? menuScrollPane.getScene() : null;
    }

    @Override
    public Object findRowItemByGrid(GridPane targetGrid) {
        return findInListByGrid(rowItems, r -> r.container, targetGrid);
    }

    @Override
    public int indexOfRowItem(Object rowItem) {
        return rowItem instanceof MenuRowItem ? rowItems.indexOf(rowItem) : -1;
    }

    @Override
    public void removeRowItem(Object rowItem) {
        if (rowItem instanceof MenuRowItem) {
            rowItems.remove(rowItem);
        }
    }

    @Override
    public void insertRowItem(int index, Object rowItem) {
        if (rowItem instanceof MenuRowItem && !rowItems.contains(rowItem)) {
            int clamped = Math.min(Math.max(0, index), rowItems.size());
            rowItems.add(clamped, (MenuRowItem) rowItem);
        }
    }

    @Override
    public PengelolaUndoManager.UndoBinding getUndoBinding() {
        return new PengelolaUndoManager.UndoBinding(
                rootPane, topHeaderBar, searchField, menuListContainer, btnTambahMenu, btnUpdateAll, "MENU");
    }

    @Override
    public PengelolaUndoManager.DeleteItemInfo buildDeleteItemInfo(GridPane targetGrid) {
        Object found = findRowItemByGrid(targetGrid);
        if (!(found instanceof MenuRowItem)) {
            return null;
        }
        MenuRowItem row = (MenuRowItem) found;
        String idMenu = safeTrim(row.idField.getText());
        String primaryKey = (row.originalId != null && !row.originalId.trim().isEmpty())
                ? row.originalId.trim()
                : idMenu;
        String namaMenu = safeTrim(row.namaField.getText());
        String harga = safeTrim(row.hargaField.getText());
        String labelNama = !namaMenu.isEmpty() ? namaMenu : "(Menu Baru)";
        String hargaFormatted = UiHelper.formatNumericString(harga);
        String badgeText = "🍕  " + labelNama + " (" + idMenu + ")"
                + (!hargaFormatted.isEmpty() ? "  •  Rp " + hargaFormatted : "");
        return new PengelolaUndoManager.DeleteItemInfo(
                primaryKey,
                "Hapus Menu Restoran?",
                badgeText,
                "Apakah Anda yakin ingin menghapus menu tersebut?");
    }

    private void filterRows(String keyword) {
        String lowerKeyword = safeLower(keyword);
        menuListContainer.getChildren().clear();

        for (MenuRowItem row : rowItems) {
            String nama = safeLower(row.namaField.getText());
            if (lowerKeyword.isEmpty() || nama.contains(lowerKeyword)) {
                menuListContainer.getChildren().add(row.container);
            }
        }
    }

    @FXML
    private void refreshList() {
        setStatusText(statusInfoLabel, "");
        menuListContainer.getChildren().clear();
        rowItems.clear();
        satuanOptions.clear();

        try {
            List<Menu> allMenus = menuDAO.getAllMenu();
            for (Menu m : allMenus) {
                if (m instanceof MenuSatuan) {
                    satuanOptions.add(m.getId() + " - " + m.getNama());
                }
            }

            for (Menu m : allMenus) {
                rowItems.add(createRow(m));
            }

            filterRows(searchField != null ? searchField.getText() : "");
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    @FXML
    private void handleTambahBaris() {
        setStatusText(statusInfoLabel, "");
        clearSearchIfPresent(searchField);

        MenuRowItem newRow = createRow(null);
        rowItems.add(0, newRow);
        menuListContainer.getChildren().add(0, newRow.container);

        menuScrollPane.setVvalue(0.0);
        newRow.namaField.requestFocus();
    }

    private String generateNextId(String prefix) {
        int max = 0;
        String upperPrefix = prefix.toUpperCase();
        for (MenuRowItem r : rowItems) {
            String currentId = safeTrim(r.idField.getText()).toUpperCase();
            if (currentId.startsWith(upperPrefix)) {
                try {
                    int num = Integer.parseInt(currentId.substring(upperPrefix.length()).replaceAll("[^0-9]", ""));
                    if (num > max) {
                        max = num;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return String.format("%s%04d", upperPrefix, max + 1);
    }

    private GridPane createRowGridPane() {
        return createRowCardGrid(
                fixedColumn(105.0, null),
                fixedColumn(80.0, null),
                growingColumn(130.0, 160.0),
                fixedColumn(155.0, HPos.CENTER),
                growingColumn(130.0, 160.0),
                growingColumn(220.0, 240.0),
                fixedColumn(65.0, HPos.CENTER),
                fixedColumn(50.0, HPos.CENTER));
    }

    private MenuRowItem createRow(Menu menu) {
        MenuRowItem item = new MenuRowItem();
        item.originalId = menu != null ? menu.getId() : null;
        item.originalNama = menu != null ? safeTrim(menu.getNama()) : "";
        item.originalHarga = menu != null ? Math.round(menu.getHarga()) : 0f;
        item.originalDeskripsi = menu != null ? safeTrim(menu.getDeskripsi()) : "";
        item.originalStatus = menu != null && menu.getStatus();
        item.originalSpesifik = "";

        GridPane grid = createRowGridPane();

        ComboBox<String> tipeBox = new ComboBox<>(FXCollections.observableArrayList("Satuan", "Paket"));
        tipeBox.setMaxWidth(Double.MAX_VALUE);
        tipeBox.getStyleClass().add("menu-input");
        UiHelper.configureDownwardDropdown(tipeBox);

        TextField idField = createReadOnlyTextField("", false);

        TextField namaField = new TextField();
        namaField.setPrefWidth(160.0);
        namaField.setMaxWidth(Double.MAX_VALUE);
        namaField.setPromptText("Nama menu");
        namaField.getStyleClass().add("menu-input");

        TextField hargaField = new TextField();
        hargaField.setMaxWidth(Double.MAX_VALUE);
        hargaField.getStyleClass().add("menu-input");
        UiHelper.applyNumericOnlyFilter(hargaField, 9);
        HBox hargaStepperBox = UiHelper.createNumberStepper(hargaField, 1000, 0, true);

        TextField deskripsiField = new TextField();
        deskripsiField.setPrefWidth(160.0);
        deskripsiField.setMaxWidth(Double.MAX_VALUE);
        deskripsiField.setPromptText("Deskripsi");
        deskripsiField.getStyleClass().add("menu-input");

        ComboBox<String> kategoriBox = new ComboBox<>(KATEGORI_LIST);
        kategoriBox.setPrefWidth(240.0);
        kategoriBox.setMaxWidth(Double.MAX_VALUE);
        kategoriBox.getStyleClass().add("menu-input");
        UiHelper.configureDownwardDropdown(kategoriBox);
        UiHelper.applyPlaceholderCell(kategoriBox, "-- Pilih Kategori");

        VBox paketItemsContainer = new VBox(5.0);
        Button addPaketItemBtn = new Button("+ Tambah Isi Paket");
        addPaketItemBtn.getStyleClass().add("add-paket-item-btn");
        addPaketItemBtn.setMaxWidth(Double.MAX_VALUE);
        addPaketItemBtn.setOnAction(e -> addPaketDropdownRow(item, null));

        VBox paketBox = new VBox(6.0, paketItemsContainer, addPaketItemBtn);
        paketBox.setPrefWidth(240.0);
        paketBox.setMaxWidth(Double.MAX_VALUE);

        StackPane spesifikCell = new StackPane(kategoriBox, paketBox);
        spesifikCell.setPrefWidth(240.0);
        spesifikCell.setMaxWidth(Double.MAX_VALUE);

        CheckBox statusCheck = new CheckBox();
        statusCheck.setSelected(true);

        Button deleteBtn = UiHelper.createTrashButton(() -> handleDeleteRow(item));

        item.container = grid;
        item.tipeBox = tipeBox;
        item.idField = idField;
        item.namaField = namaField;
        item.hargaField = hargaField;
        item.deskripsiField = deskripsiField;
        item.kategoriBox = kategoriBox;
        item.paketItemsContainer = paketItemsContainer;
        item.statusCheck = statusCheck;

        tipeBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean isPaket = "Paket".equals(newVal);
            setPaneVisible(kategoriBox, !isPaket);
            setPaneVisible(paketBox, isPaket);
            if (item.originalId == null) {
                idField.setText(generateNextId(isPaket ? "P" : "M"));
            }
            if (isPaket && item.paketItemCombos.isEmpty()) {
                addPaketDropdownRow(item, null);
            }
        });

        if (menu != null) {
            idField.setText(menu.getId());
            namaField.setText(menu.getNama());
            hargaField.setText(String.format("%.0f", menu.getHarga()));
            deskripsiField.setText(menu.getDeskripsi());
            statusCheck.setSelected(menu.getStatus());
            tipeBox.setDisable(true);

            if (menu instanceof MenuPaket) {
                tipeBox.setValue("Paket");
                setPaneVisible(kategoriBox, false);
                setPaneVisible(paketBox, true);

                String rawDaftar = ((MenuPaket) menu).getDaftarMenu();
                item.paketItemsContainer.getChildren().clear();
                item.paketItemCombos.clear();

                StringBuilder normDaftar = new StringBuilder();
                if (rawDaftar != null && !rawDaftar.trim().isEmpty()) {
                    for (String code : rawDaftar.split("[;,]")) {
                        String cleanCode = code.trim();
                        if (!cleanCode.isEmpty()) {
                            addPaketDropdownRow(item, cleanCode);
                            if (normDaftar.length() > 0) {
                                normDaftar.append(";");
                            }
                            normDaftar.append(cleanCode);
                        }
                    }
                }
                item.originalSpesifik = normDaftar.toString();
                if (item.paketItemCombos.isEmpty()) {
                    addPaketDropdownRow(item, null);
                }
            } else if (menu instanceof MenuSatuan) {
                tipeBox.setValue("Satuan");
                setPaneVisible(kategoriBox, true);
                setPaneVisible(paketBox, false);

                String kat = ((MenuSatuan) menu).getKategori();
                if (kat != null && !kat.trim().isEmpty()) {
                    kategoriBox.setValue(KATEGORI_LIST.contains(kat) ? kat : "Lainnya");
                }
                item.originalSpesifik = kategoriBox.getValue() != null ? kategoriBox.getValue() : "";
            }
        } else {
            idField.setText(generateNextId("M"));
            tipeBox.setValue("Satuan");
            hargaField.clear();
            kategoriBox.setValue(null);
            setPaneVisible(kategoriBox, true);
            setPaneVisible(paketBox, false);
        }

        centerVertically(tipeBox, idField, namaField, hargaStepperBox, deskripsiField, spesifikCell, statusCheck, deleteBtn);

        grid.add(tipeBox, 0, 0);
        grid.add(idField, 1, 0);
        grid.add(namaField, 2, 0);
        grid.add(hargaStepperBox, 3, 0);
        grid.add(deskripsiField, 4, 0);
        grid.add(spesifikCell, 5, 0);
        grid.add(statusCheck, 6, 0);
        grid.add(deleteBtn, 7, 0);

        return item;
    }

    private void addPaketDropdownRow(MenuRowItem item, String selectedMenuId) {
        HBox itemRow = new HBox(5.0);
        itemRow.setAlignment(Pos.CENTER_LEFT);

        ComboBox<String> combo = new ComboBox<>(satuanOptions);
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.getStyleClass().add("menu-input");
        UiHelper.configureDownwardDropdown(combo);
        UiHelper.applyPlaceholderCell(combo, "-- Pilih Isi Paket");
        HBox.setHgrow(combo, Priority.ALWAYS);

        if (selectedMenuId != null && !selectedMenuId.trim().isEmpty()) {
            for (String opt : satuanOptions) {
                if (opt.toUpperCase().startsWith(selectedMenuId.toUpperCase() + " -")) {
                    combo.setValue(opt);
                    break;
                }
            }
            if (combo.getValue() == null) {
                combo.setValue(selectedMenuId);
            }
        } else {
            combo.setValue(null);
        }

        Button removeBtn = new Button("✕");
        removeBtn.getStyleClass().add("remove-paket-item-btn");
        removeBtn.setOnAction(e -> {
            if (item.paketItemCombos.size() > 1) {
                item.paketItemCombos.remove(combo);
                item.paketItemsContainer.getChildren().remove(itemRow);
            }
        });

        item.paketItemCombos.add(combo);
        itemRow.getChildren().addAll(combo, removeBtn);
        item.paketItemsContainer.getChildren().add(itemRow);
    }

    private List<String> findPaketUsingMenuInUi(MenuRowItem targetItem, String targetId) {
        List<String> paketTerkait = new ArrayList<>();
        if (targetId == null || targetId.trim().isEmpty()) {
            return paketTerkait;
        }
        String upperTarget = targetId.trim().toUpperCase();
        for (MenuRowItem row : rowItems) {
            if (row == targetItem) {
                continue;
            }
            String rowId = safeTrim(row.idField.getText());
            boolean isPaket = "Paket".equals(row.tipeBox.getValue()) || rowId.toUpperCase().startsWith("P");
            if (!isPaket) {
                continue;
            }
            for (ComboBox<String> combo : row.paketItemCombos) {
                String val = combo.getValue();
                if (val == null || val.trim().isEmpty()) {
                    continue;
                }
                String idPart = val.contains(" - ") ? val.split(" - ")[0].trim() : val.trim();
                if (upperTarget.equals(idPart.toUpperCase())) {
                    String namaPaket = safeTrim(row.namaField.getText());
                    paketTerkait.add(rowId + (namaPaket.isEmpty() ? "" : " (" + namaPaket + ")"));
                    break;
                }
            }
        }
        return paketTerkait;
    }

    private void handleDeleteRow(MenuRowItem item) {
        String targetId = (item.originalId != null && !item.originalId.trim().isEmpty())
                ? item.originalId.trim()
                : safeTrim(item.idField.getText());

        boolean isPaket = "Paket".equals(item.tipeBox.getValue()) || targetId.toUpperCase().startsWith("P");
        if (!isPaket && !targetId.isEmpty()) {
            List<String> paketTerkait = findPaketUsingMenuInUi(item, targetId);
            if (!paketTerkait.isEmpty()) {
                showAlert("Gagal Menghapus",
                        "Menu " + targetId + " tidak dapat dihapus karena masih digunakan pada Menu Paket: "
                                + String.join(", ", paketTerkait));
                return;
            }
        }

        if (item.originalId != null && !item.originalId.trim().isEmpty()) {
            try {
                menuDAO.deleteMenu(item.originalId);
                setStatusText(statusInfoLabel, "Menu " + item.originalId + " berhasil dihapus");
            } catch (SQLException e) {
                showAlert("Gagal Menghapus", e.getMessage());
                return;
            }
        }

        if (!isPaket && !targetId.isEmpty()) {
            String upperPrefix = targetId.toUpperCase() + " -";
            satuanOptions.removeIf(opt -> opt != null && opt.toUpperCase().startsWith(upperPrefix));
        }

        rowItems.remove(item);
        menuListContainer.getChildren().remove(item.container);
    }

    @FXML
    private void handleUpdateAll() {
        setStatusText(statusInfoLabel, "");
        List<Menu> validatedMenus = new ArrayList<>();

        for (MenuRowItem row : rowItems) {
            String id = safeTrim(row.idField.getText());
            String nama = safeTrim(row.namaField.getText());
            String hargaText = safeTrim(row.hargaField.getText());
            String deskripsi = safeTrim(row.deskripsiField.getText());
            boolean status = row.statusCheck.isSelected();
            boolean isPaket = "Paket".equals(row.tipeBox.getValue()) || id.toUpperCase().startsWith("P");

            if (nama.isEmpty()) {
                showAlert("Data Belum Lengkap", "Nama Menu pada ID " + id + " wajib diisi!");
                row.namaField.requestFocus();
                return;
            }

            if (hargaText.isEmpty()) {
                showAlert("Data Belum Lengkap", "Harga pada menu " + id + " (" + nama + ") wajib diisi!");
                row.hargaField.requestFocus();
                return;
            }

            float harga;
            try {
                harga = Float.parseFloat(hargaText);
                if (harga <= 0) {
                    showAlert("Harga Tidak Valid", "Harga pada menu " + id + " (" + nama + ") harus lebih dari 0!");
                    row.hargaField.requestFocus();
                    return;
                }
            } catch (NumberFormatException e) {
                showAlert("Harga Tidak Valid", "Harga pada menu " + id + " (" + nama + ") harus berupa angka!");
                row.hargaField.requestFocus();
                return;
            }

            if (deskripsi.isEmpty()) {
                showAlert("Data Belum Lengkap", "Deskripsi pada menu " + id + " (" + nama + ") wajib diisi!");
                row.deskripsiField.requestFocus();
                return;
            }

            if (isPaket) {
                if (row.paketItemCombos.isEmpty()) {
                    showAlert("Data Belum Lengkap",
                            "Menu Paket " + id + " (" + nama + ") wajib memiliki minimal 1 isi paket!");
                    return;
                }

                StringBuilder sb = new StringBuilder();
                for (ComboBox<String> c : row.paketItemCombos) {
                    String val = c.getValue();
                    if (val == null || val.trim().isEmpty()) {
                        showAlert("Data Belum Lengkap",
                                "Silakan pilih semua item pada '-- Pilih Isi Paket' untuk menu "
                                        + id + " (" + nama + ")!");
                        c.requestFocus();
                        return;
                    }
                    String idPart = val.contains(" - ") ? val.split(" - ")[0].trim() : val.trim();
                    if (sb.length() > 0) {
                        sb.append(";");
                    }
                    sb.append(idPart);
                }
                validatedMenus.add(new MenuPaket(id, nama, harga, deskripsi, sb.toString(), status));
            } else {
                String kat = row.kategoriBox.getValue();
                if (kat == null || kat.trim().isEmpty()) {
                    showAlert("Data Belum Lengkap",
                            "Silakan pilih '-- Pilih Kategori' untuk menu " + id + " (" + nama + ")!");
                    row.kategoriBox.requestFocus();
                    return;
                }
                validatedMenus.add(new MenuSatuan(id, nama, harga, deskripsi, kat, status));
            }
        }

        try {
            int updatedCount = 0;
            for (int i = 0; i < rowItems.size(); i++) {
                MenuRowItem row = rowItems.get(i);
                Menu menuObj = validatedMenus.get(i);

                if (row.originalId == null || row.originalId.isEmpty()) {
                    menuDAO.saveMenu(menuObj);
                    row.originalId = menuObj.getId();
                    updatedCount++;
                } else {
                    String spesifikBaru = menuObj.getSpesifikValue();
                    boolean spesifikBerubah = (menuObj instanceof MenuPaket)
                            ? !spesifikBaru.equalsIgnoreCase(row.originalSpesifik)
                            : !spesifikBaru.equals(row.originalSpesifik);

                    boolean changed = !menuObj.getId().equals(row.originalId)
                            || !menuObj.getNama().equals(row.originalNama)
                            || Float.compare(menuObj.getHarga(), row.originalHarga) != 0
                            || !menuObj.getDeskripsi().equals(row.originalDeskripsi)
                            || menuObj.getStatus() != row.originalStatus
                            || spesifikBerubah;

                    if (changed) {
                        menuDAO.updateMenu(menuObj, row.originalId);
                        row.originalId = menuObj.getId();
                        updatedCount++;
                    }
                }
            }

            if (updatedCount > 0) {
                refreshList();
                setStatusText(statusInfoLabel,
                        "Perubahan berhasil disimpan (" + updatedCount + " baris diperbarui)!");
            } else {
                setStatusText(statusInfoLabel, "Tidak ada perubahan menu yang perlu disimpan");
            }
        } catch (SQLException e) {
            showAlert("Gagal Menyimpan Perubahan", e.getMessage());
        }
    }
}