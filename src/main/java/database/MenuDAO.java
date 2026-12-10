package main.java.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import main.java.model.Menu;
import main.java.model.MenuPaket;
import main.java.model.MenuSatuan;

public class MenuDAO extends BaseDAO {

    public static final class MenuUpdateEntry {
        private final Menu menu;
        private final String oldId;

        public MenuUpdateEntry(Menu menu, String oldId) {
            this.menu = menu;
            this.oldId = oldId;
        }

        public Menu getMenu() {
            return menu;
        }

        public String getOldId() {
            return oldId;
        }
    }

    public List<Menu> getAllMenu() throws SQLException {
        return executeQuery(conn -> {
            List<Menu> listMenu = new ArrayList<>();
            String sql = "SELECT m.id, m.nama, m.harga, m.deskripsi, m.status_tersedia, "
                    + "ms.kategori, mp.daftar_menu "
                    + "FROM public.menu m "
                    + "LEFT JOIN public.menu_satuan ms ON m.id = ms.id_menu "
                    + "LEFT JOIN public.menu_paket mp ON m.id = mp.id_menu "
                    + "ORDER BY m.id ASC";

            try (Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery(sql)) {
                while (rs.next()) {
                    listMenu.add(mapMenu(rs));
                }
            }
            return listMenu;
        });
    }

    public void saveMenu(Menu menu) throws SQLException {
        executeInTransaction(conn -> insertMenuInConnection(conn, menu));
    }

    public void updateMenu(Menu menu, String oldId) throws SQLException {
        executeInTransaction(conn -> updateMenuInConnection(conn, menu, oldId));
    }

    public void saveAndUpdateMenus(List<Menu> toInsert, List<MenuUpdateEntry> toUpdate) throws SQLException {
        if ((toInsert == null || toInsert.isEmpty()) && (toUpdate == null || toUpdate.isEmpty())) {
            return;
        }
        executeInTransaction(conn -> {
            if (toInsert != null) {
                for (Menu menu : toInsert) {
                    insertMenuInConnection(conn, menu);
                }
            }
            if (toUpdate != null) {
                for (MenuUpdateEntry entry : toUpdate) {
                    updateMenuInConnection(conn, entry.getMenu(), entry.getOldId());
                }
            }
        });
    }

    public void deleteMenu(String id) throws SQLException {
        executeInTransaction(conn -> {
            List<String> paketTerkait = findPaketUsingMenu(conn, id);
            if (!paketTerkait.isEmpty()) {
                throw new SQLException("Menu " + id + " tidak dapat dihapus karena masih digunakan pada Menu Paket: "
                        + String.join(", ", paketTerkait));
            }
            try (PreparedStatement pstmt = conn.prepareStatement("DELETE FROM public.menu WHERE id = ?")) {
                pstmt.setString(1, id);
                pstmt.executeUpdate();
            }
        });
    }

    private void insertMenuInConnection(Connection conn, Menu menu) throws SQLException {
        String sql = "INSERT INTO public.menu (id, nama, harga, deskripsi, status_tersedia) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, menu.getId());
            pstmt.setString(2, menu.getNama());
            pstmt.setFloat(3, menu.getHarga());
            pstmt.setString(4, menu.getDeskripsi());
            pstmt.setBoolean(5, menu.getStatus());
            pstmt.executeUpdate();
        }

        String subSql = menu.isPaket()
                ? "INSERT INTO public.menu_paket (id_menu, daftar_menu) VALUES (?, ?)"
                : "INSERT INTO public.menu_satuan (id_menu, kategori) VALUES (?, ?)";
        try (PreparedStatement subStmt = conn.prepareStatement(subSql)) {
            subStmt.setString(1, menu.getId());
            subStmt.setString(2, menu.getSpesifikValue());
            subStmt.executeUpdate();
        }
    }

    private void updateMenuInConnection(Connection conn, Menu menu, String oldId) throws SQLException {
        String sql = "UPDATE public.menu SET id = ?, nama = ?, harga = ?, deskripsi = ?, status_tersedia = ? WHERE id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, menu.getId());
            pstmt.setString(2, menu.getNama());
            pstmt.setFloat(3, menu.getHarga());
            pstmt.setString(4, menu.getDeskripsi());
            pstmt.setBoolean(5, menu.getStatus());
            pstmt.setString(6, oldId);
            pstmt.executeUpdate();
        }

        String deleteOppositeSql = menu.isPaket()
                ? "DELETE FROM public.menu_satuan WHERE id_menu = ?"
                : "DELETE FROM public.menu_paket WHERE id_menu = ?";
        try (PreparedStatement del = conn.prepareStatement(deleteOppositeSql)) {
            del.setString(1, menu.getId());
            del.executeUpdate();
        }

        String updateSubSql = menu.isPaket()
                ? "UPDATE public.menu_paket SET daftar_menu = ? WHERE id_menu = ?"
                : "UPDATE public.menu_satuan SET kategori = ? WHERE id_menu = ?";
        String insertSubSql = menu.isPaket()
                ? "INSERT INTO public.menu_paket (id_menu, daftar_menu) VALUES (?, ?)"
                : "INSERT INTO public.menu_satuan (id_menu, kategori) VALUES (?, ?)";

        String spesifikValue = menu.getSpesifikValue();
        try (PreparedStatement subStmt = conn.prepareStatement(updateSubSql)) {
            subStmt.setString(1, spesifikValue);
            subStmt.setString(2, menu.getId());
            if (subStmt.executeUpdate() == 0) {
                try (PreparedStatement ins = conn.prepareStatement(insertSubSql)) {
                    ins.setString(1, menu.getId());
                    ins.setString(2, spesifikValue);
                    ins.executeUpdate();
                }
            }
        }
    }

    private List<String> findPaketUsingMenu(Connection conn, String idMenu) throws SQLException {
        List<String> paketTerkait = new ArrayList<>();
        if (idMenu == null || idMenu.trim().isEmpty()) {
            return paketTerkait;
        }
        String targetId = idMenu.trim().toUpperCase();
        String sql = "SELECT m.id, m.nama, mp.daftar_menu "
                + "FROM public.menu_paket mp "
                + "JOIN public.menu m ON mp.id_menu = m.id "
                + "WHERE UPPER(m.id) <> ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, targetId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    String daftar = rs.getString("daftar_menu");
                    if (daftar == null || daftar.trim().isEmpty()) {
                        continue;
                    }
                    for (String token : daftar.split("[;,]")) {
                        if (targetId.equals(token.trim().toUpperCase())) {
                            paketTerkait.add(rs.getString("id") + " (" + rs.getString("nama") + ")");
                            break;
                        }
                    }
                }
            }
        }
        return paketTerkait;
    }

    static Menu mapMenu(ResultSet rs) throws SQLException {
        return mapMenu(rs, "id", "nama");
    }

    static Menu mapMenu(ResultSet rs, String idCol, String namaCol) throws SQLException {
        String id = rs.getString(idCol);
        String nama = rs.getString(namaCol);
        float harga = rs.getFloat("harga");
        String deskripsi = rs.getString("deskripsi");
        boolean status = rs.getBoolean("status_tersedia");
        String kategori = rs.getString("kategori");
        String daftarMenu = rs.getString("daftar_menu");

        if ((id != null && id.toUpperCase().startsWith("P")) || daftarMenu != null) {
            return new MenuPaket(id, nama, harga, deskripsi, daftarMenu != null ? daftarMenu : "", status);
        }
        return new MenuSatuan(id, nama, harga, deskripsi, kategori != null ? kategori : "", status);
    }
}