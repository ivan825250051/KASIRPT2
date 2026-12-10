package main.java.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import main.java.database.MenuDAO;
import main.java.model.Menu;
import main.java.model.MenuPaket;
import main.java.model.MenuSatuan;
import main.java.util.UiHelper;

public class DaftarMenuController extends BaseTableController {
    private static final String[] BADGE_CLASSES = {
            "menu-id-readonly", "badge-success", "badge-danger"
    };

    @FXML
    private VBox memberCatalogPane;
    @FXML
    private TextField searchCatalogField;
    @FXML
    private VBox memberCatalogListContainer;

    private final MenuDAO menuDAO = new MenuDAO();
    private final List<CatalogRowItem> catalogRowItems = new ArrayList<>();

    private static class CatalogRowItem {
        String searchKey;
        GridPane container;
    }

    @FXML
    public void initialize() {
        addSearchListener(searchCatalogField, this::filterCatalogRows);
        refreshData();
    }

    @Override
    protected Scene getActiveScene() {
        return memberCatalogPane != null ? memberCatalogPane.getScene() : null;
    }

    @FXML
    @Override
    public void refreshData() {
        if (memberCatalogListContainer == null) {
            return;
        }
        memberCatalogListContainer.getChildren().clear();
        catalogRowItems.clear();

        try {
            List<Menu> allMenus = menuDAO.getAllMenu();
            Map<String, String> satuanNameMap = new HashMap<>();
            for (Menu m : allMenus) {
                satuanNameMap.put(m.getId().trim().toUpperCase(), m.getNama());
            }

            for (Menu m : allMenus) {
                catalogRowItems.add(createCatalogRow(m, satuanNameMap));
            }
            filterCatalogRows(searchCatalogField != null ? searchCatalogField.getText() : "");
        } catch (SQLException e) {
            showAlert("Database Error", e.getMessage());
        }
    }

    private void filterCatalogRows(String keyword) {
        if (memberCatalogListContainer == null) {
            return;
        }
        String lower = safeLower(keyword);
        memberCatalogListContainer.getChildren().clear();

        for (CatalogRowItem row : catalogRowItems) {
            if (lower.isEmpty() || row.searchKey.contains(lower)) {
                memberCatalogListContainer.getChildren().add(row.container);
            }
        }
    }

    private CatalogRowItem createCatalogRow(Menu menu, Map<String, String> satuanNameMap) {
        CatalogRowItem item = new CatalogRowItem();
        String tipe = menu.getTipeMenu();
        String nama = menu.getNama() != null ? menu.getNama() : "-";
        String hargaText = UiHelper.formatRupiah(menu.getHarga());
        String deskripsi = menu.getDeskripsi() != null ? menu.getDeskripsi() : "-";

        String infoSpesifik;
        if (menu instanceof MenuPaket) {
            String rawDaftar = ((MenuPaket) menu).getDaftarMenu();
            StringBuilder sb = new StringBuilder();
            if (rawDaftar != null && !rawDaftar.trim().isEmpty()) {
                for (String code : rawDaftar.split("[;,]")) {
                    String trimmed = code.trim().toUpperCase();
                    if (!trimmed.isEmpty()) {
                        if (sb.length() > 0) {
                            sb.append("\n");
                        }
                        String mName = satuanNameMap.getOrDefault(trimmed, trimmed);
                        sb.append("• ").append(mName);
                    }
                }
            }
            infoSpesifik = sb.length() > 0 ? sb.toString() : "-";
        } else if (menu instanceof MenuSatuan) {
            infoSpesifik = ((MenuSatuan) menu).getKategori();
        } else {
            infoSpesifik = "-";
        }

        boolean tersedia = menu.getStatus();
        item.searchKey = (tipe + " " + nama + " " + deskripsi + " " + infoSpesifik).toLowerCase();

        GridPane grid = createRowCardGrid(
                fixedColumn(85.0, HPos.CENTER),
                growingColumn(150.0, 185.0),
                fixedColumn(120.0, HPos.CENTER),
                growingColumn(160.0, 200.0),
                growingColumn(200.0, 250.0),
                fixedColumn(95.0, HPos.CENTER));

        Label tipeLabel = UiHelper.createReadOnlyLabel(tipe, true);
        Label namaLabel = UiHelper.createReadOnlyLabel(nama, false);
        Label hargaLabel = UiHelper.createReadOnlyLabel(hargaText, true);
        Label deskripsiLabel = UiHelper.createReadOnlyLabel(deskripsi, false);
        Label spesifikLabel = UiHelper.createReadOnlyLabel(infoSpesifik, false);
        Label statusLabel = UiHelper.createReadOnlyLabel(tersedia ? "Tersedia" : "Habis", true);
        UiHelper.setSingleStyleClass(statusLabel, tersedia ? "badge-success" : "badge-danger", BADGE_CLASSES);

        centerVertically(tipeLabel, namaLabel, hargaLabel, deskripsiLabel, spesifikLabel, statusLabel);

        grid.add(tipeLabel, 0, 0);
        grid.add(namaLabel, 1, 0);
        grid.add(hargaLabel, 2, 0);
        grid.add(deskripsiLabel, 3, 0);
        grid.add(spesifikLabel, 4, 0);
        grid.add(statusLabel, 5, 0);

        item.container = grid;
        return item;
    }
}