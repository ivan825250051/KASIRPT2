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
        executeInTransaction(conn -> {
            String sql = "INSERT INTO public.menu (id, nama, harga, deskripsi, status_tersedia) VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, menu.getId());
                pstmt.setString(2, menu.getNama());
                pstmt.setFloat(3, menu.getHarga());
                pstmt.setString(4, menu.getDeskripsi());
                pstmt.setBoolean(5, menu.getStatus());
                pstmt.executeUpdate();
            }

            if (menu instanceof MenuPaket) {
                try (PreparedStatement subStmt = conn.prepareStatement(
                        "INSERT INTO public.menu_paket (id_menu, daftar_menu) VALUES (?, ?)")) {
                    subStmt.setString(1, menu.getId());
                    subStmt.setString(2, ((MenuPaket) menu).getDaftarMenu());
                    subStmt.executeUpdate();
                }
            } else if (menu instanceof MenuSatuan) {
                try (PreparedStatement subStmt = conn.prepareStatement(
                        "INSERT INTO public.menu_satuan (id_menu, kategori) VALUES (?, ?)")) {
                    subStmt.setString(1, menu.getId());
                    subStmt.setString(2, ((MenuSatuan) menu).getKategori());
                    subStmt.executeUpdate();
                }
            }
        });
    }

    public void updateMenu(Menu menu, String oldId) throws SQLException {
        executeInTransaction(conn -> {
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

            if (menu instanceof MenuPaket) {
                try (PreparedStatement del = conn.prepareStatement(
                        "DELETE FROM public.menu_satuan WHERE id_menu = ?")) {
                    del.setString(1, menu.getId());
                    del.executeUpdate();
                }

                String daftarMenu = ((MenuPaket) menu).getDaftarMenu();
                try (PreparedStatement subStmt = conn.prepareStatement(
                        "UPDATE public.menu_paket SET daftar_menu = ? WHERE id_menu = ?")) {
                    subStmt.setString(1, daftarMenu);
                    subStmt.setString(2, menu.getId());
                    if (subStmt.executeUpdate() == 0) {
                        try (PreparedStatement ins = conn.prepareStatement(
                                "INSERT INTO public.menu_paket (id_menu, daftar_menu) VALUES (?, ?)")) {
                            ins.setString(1, menu.getId());
                            ins.setString(2, daftarMenu);
                            ins.executeUpdate();
                        }
                    }
                }
            } else if (menu instanceof MenuSatuan) {
                try (PreparedStatement del = conn.prepareStatement(
                        "DELETE FROM public.menu_paket WHERE id_menu = ?")) {
                    del.setString(1, menu.getId());
                    del.executeUpdate();
                }

                String kategori = ((MenuSatuan) menu).getKategori();
                try (PreparedStatement subStmt = conn.prepareStatement(
                        "UPDATE public.menu_satuan SET kategori = ? WHERE id_menu = ?")) {
                    subStmt.setString(1, kategori);
                    subStmt.setString(2, menu.getId());
                    if (subStmt.executeUpdate() == 0) {
                        try (PreparedStatement ins = conn.prepareStatement(
                                "INSERT INTO public.menu_satuan (id_menu, kategori) VALUES (?, ?)")) {
                            ins.setString(1, menu.getId());
                            ins.setString(2, kategori);
                            ins.executeUpdate();
                        }
                    }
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

    private Menu mapMenu(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String nama = rs.getString("nama");
        float harga = rs.getFloat("harga");
        String deskripsi = rs.getString("deskripsi");
        boolean status = rs.getBoolean("status_tersedia");
        String kategori = rs.getString("kategori");
        String daftarMenu = rs.getString("daftar_menu");

        if (id.toUpperCase().startsWith("P") || daftarMenu != null) {
            return new MenuPaket(id, nama, harga, deskripsi, daftarMenu != null ? daftarMenu : "", status);
        }
        return new MenuSatuan(id, nama, harga, deskripsi, kategori != null ? kategori : "", status);
    }
}