package main.java.database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class UndoBackupDAO extends BaseDAO {
    public static class RecordBackup {
        private final String category;
        private final String key;
        private boolean existedInDb;

        private String menuNama;
        private float menuHarga;
        private String menuDeskripsi;
        private boolean menuStatus;
        private String menuSatuanKategori;
        private String menuPaketDaftar;

        private String mbrNama;
        private String mbrPassword;
        private int mbrMeja;
        private int mbrPoin;
        private int mbrAkumulasi;

        private String ksrPassword;
        private boolean ksrStatusLogin;
        private boolean ksrIsPengelola;

        private String vcrIdMenu;
        private boolean vcrIsUsed;
        private String vcrIdPelanggan;

        private Timestamp strWaktu;
        private String strKasir;
        private String strIdPelanggan;
        private String strNamaPelanggan;
        private int strNoMeja;
        private boolean strIsMember;
        private double strTotalHarga;
        private int strPoinDidapat;
        private boolean strSudahDiambil;
        private final List<Object[]> strItems = new ArrayList<>();

        public RecordBackup(String category, String key) {
            this.category = category;
            this.key = key;
        }

        public boolean existedInDb() {
            return existedInDb;
        }
    }

    public RecordBackup captureBeforeDelete(String category, String key) {
        if (key == null || key.trim().isEmpty()) {
            return null;
        }
        RecordBackup b = new RecordBackup(category, key.trim());
        try {
            executeUpdate(conn -> {
                if ("MENU".equals(category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT nama, harga, deskripsi, status_tersedia FROM public.menu WHERE id = ?")) {
                        ps.setString(1, b.key);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                b.existedInDb = true;
                                b.menuNama = rs.getString("nama");
                                b.menuHarga = rs.getFloat("harga");
                                b.menuDeskripsi = rs.getString("deskripsi");
                                b.menuStatus = rs.getBoolean("status_tersedia");
                            }
                        }
                    }
                    if (b.existedInDb) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "SELECT kategori FROM public.menu_satuan WHERE id_menu = ?")) {
                            ps.setString(1, b.key);
                            try (ResultSet rs = ps.executeQuery()) {
                                if (rs.next()) {
                                    b.menuSatuanKategori = rs.getString("kategori");
                                }
                            }
                        }
                        try (PreparedStatement ps = conn.prepareStatement(
                                "SELECT daftar_menu FROM public.menu_paket WHERE id_menu = ?")) {
                            ps.setString(1, b.key);
                            try (ResultSet rs = ps.executeQuery()) {
                                if (rs.next()) {
                                    b.menuPaketDaftar = rs.getString("daftar_menu");
                                }
                            }
                        }
                    }
                } else if ("MEMBER".equals(category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT nama, password, no_meja, poin, akumulasi_poin FROM public.pelanggan WHERE id_pelanggan = ?")) {
                        ps.setString(1, b.key);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                b.existedInDb = true;
                                b.mbrNama = rs.getString("nama");
                                b.mbrPassword = rs.getString("password");
                                b.mbrMeja = rs.getInt("no_meja");
                                b.mbrPoin = rs.getInt("poin");
                                b.mbrAkumulasi = rs.getInt("akumulasi_poin");
                            }
                        }
                    }
                } else if ("KASIR".equals(category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT password, status_login, is_pengelola FROM public.kasir WHERE username = ?")) {
                        ps.setString(1, b.key);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                b.existedInDb = true;
                                b.ksrPassword = rs.getString("password");
                                b.ksrStatusLogin = rs.getBoolean("status_login");
                                b.ksrIsPengelola = rs.getBoolean("is_pengelola");
                            }
                        }
                    }
                } else if ("VOUCHER".equals(category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT id_menu, is_used, id_pelanggan FROM public.voucher WHERE kode_voucher = ?")) {
                        ps.setString(1, b.key);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                b.existedInDb = true;
                                b.vcrIdMenu = rs.getString("id_menu");
                                b.vcrIsUsed = rs.getBoolean("is_used");
                                b.vcrIdPelanggan = rs.getString("id_pelanggan");
                            }
                        }
                    }
                } else if ("TRANSAKSI".equals(category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT waktu, username_kasir, id_pelanggan, nama_pelanggan, no_meja, is_member, "
                                    + "total_harga, poin_didapat, COALESCE(sudah_diambil, false) AS diambil "
                                    + "FROM public.struk WHERE id_transaksi = ?")) {
                        ps.setString(1, b.key);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                b.existedInDb = true;
                                b.strWaktu = rs.getTimestamp("waktu");
                                b.strKasir = rs.getString("username_kasir");
                                b.strIdPelanggan = rs.getString("id_pelanggan");
                                b.strNamaPelanggan = rs.getString("nama_pelanggan");
                                b.strNoMeja = rs.getInt("no_meja");
                                b.strIsMember = rs.getBoolean("is_member");
                                b.strTotalHarga = rs.getDouble("total_harga");
                                b.strPoinDidapat = rs.getInt("poin_didapat");
                                b.strSudahDiambil = rs.getBoolean("diambil");
                            }
                        }
                    }
                    if (b.existedInDb) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "SELECT id_item, id_transaksi, id_menu, nama_menu, harga_satuan, jumlah, subtotal "
                                        + "FROM public.item_pesanan WHERE id_transaksi = ?")) {
                            ps.setString(1, b.key);
                            try (ResultSet rs = ps.executeQuery()) {
                                while (rs.next()) {
                                    b.strItems.add(new Object[] {
                                            rs.getInt("id_item"),
                                            rs.getString("id_transaksi"),
                                            rs.getString("id_menu"),
                                            rs.getString("nama_menu"),
                                            rs.getDouble("harga_satuan"),
                                            rs.getInt("jumlah"),
                                            rs.getDouble("subtotal")
                                    });
                                }
                            }
                        }
                    }
                }
            });
        } catch (Exception ignored) {
        }
        return b;
    }

    public void restore(RecordBackup b) {
        if (b == null || !b.existedInDb) {
            return;
        }
        try {
            executeInTransaction(conn -> {
                if ("MENU".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO public.menu (id, nama, harga, deskripsi, status_tersedia) VALUES (?, ?, ?, ?, ?) ON CONFLICT (id) DO NOTHING")) {
                        ps.setString(1, b.key);
                        ps.setString(2, b.menuNama);
                        ps.setFloat(3, b.menuHarga);
                        ps.setString(4, b.menuDeskripsi);
                        ps.setBoolean(5, b.menuStatus);
                        ps.executeUpdate();
                    }
                    if (b.menuSatuanKategori != null) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO public.menu_satuan (id_menu, kategori) VALUES (?, ?) ON CONFLICT (id_menu) DO NOTHING")) {
                            ps.setString(1, b.key);
                            ps.setString(2, b.menuSatuanKategori);
                            ps.executeUpdate();
                        }
                    }
                    if (b.menuPaketDaftar != null) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO public.menu_paket (id_menu, daftar_menu) VALUES (?, ?) ON CONFLICT (id_menu) DO NOTHING")) {
                            ps.setString(1, b.key);
                            ps.setString(2, b.menuPaketDaftar);
                            ps.executeUpdate();
                        }
                    }
                } else if ("MEMBER".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO public.pelanggan (id_pelanggan, nama, password, no_meja, poin, akumulasi_poin) VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (id_pelanggan) DO NOTHING")) {
                        ps.setString(1, b.key);
                        ps.setString(2, b.mbrNama);
                        ps.setString(3, b.mbrPassword);
                        setNullablePositiveInt(ps, 4, b.mbrMeja);
                        ps.setInt(5, b.mbrPoin);
                        ps.setInt(6, b.mbrAkumulasi);
                        ps.executeUpdate();
                    }
                } else if ("KASIR".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO public.kasir (username, password, status_login, is_pengelola) VALUES (?, ?, ?, ?) ON CONFLICT (username) DO NOTHING")) {
                        ps.setString(1, b.key);
                        ps.setString(2, b.ksrPassword);
                        ps.setBoolean(3, b.ksrStatusLogin);
                        ps.setBoolean(4, b.ksrIsPengelola);
                        ps.executeUpdate();
                    }
                } else if ("VOUCHER".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO public.voucher (kode_voucher, id_menu, is_used, id_pelanggan) VALUES (?, ?, ?, ?) ON CONFLICT (kode_voucher) DO NOTHING")) {
                        ps.setString(1, b.key);
                        ps.setString(2, b.vcrIdMenu);
                        ps.setBoolean(3, b.vcrIsUsed);
                        setNullableString(ps, 4, b.vcrIdPelanggan);
                        ps.executeUpdate();
                    }
                } else if ("TRANSAKSI".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO public.struk (id_transaksi, waktu, username_kasir, id_pelanggan, nama_pelanggan, no_meja, is_member, total_harga, poin_didapat, sudah_diambil) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id_transaksi) DO NOTHING")) {
                        ps.setString(1, b.key);
                        ps.setTimestamp(2, b.strWaktu);
                        ps.setString(3, b.strKasir);
                        setNullableString(ps, 4, b.strIdPelanggan);
                        ps.setString(5, b.strNamaPelanggan);
                        ps.setInt(6, b.strNoMeja);
                        ps.setBoolean(7, b.strIsMember);
                        ps.setDouble(8, b.strTotalHarga);
                        ps.setInt(9, b.strPoinDidapat);
                        ps.setBoolean(10, b.strSudahDiambil);
                        ps.executeUpdate();
                    }
                    for (Object[] itemRow : b.strItems) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO public.item_pesanan (id_item, id_transaksi, id_menu, nama_menu, harga_satuan, jumlah, subtotal) VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id_item) DO NOTHING")) {
                            ps.setInt(1, (Integer) itemRow[0]);
                            ps.setString(2, (String) itemRow[1]);
                            ps.setString(3, (String) itemRow[2]);
                            ps.setString(4, (String) itemRow[3]);
                            ps.setDouble(5, (Double) itemRow[4]);
                            ps.setInt(6, (Integer) itemRow[5]);
                            ps.setDouble(7, (Double) itemRow[6]);
                            ps.executeUpdate();
                        }
                    }
                }
            });
        } catch (Exception ignored) {
        }
    }

    public void delete(RecordBackup b) {
        if (b == null || !b.existedInDb) {
            return;
        }
        try {
            executeInTransaction(conn -> {
                if ("MENU".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.menu WHERE id = ?")) {
                        ps.setString(1, b.key);
                        ps.executeUpdate();
                    }
                } else if ("MEMBER".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.pelanggan WHERE id_pelanggan = ?")) {
                        ps.setString(1, b.key);
                        ps.executeUpdate();
                    }
                } else if ("KASIR".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.kasir WHERE username = ?")) {
                        ps.setString(1, b.key);
                        ps.executeUpdate();
                    }
                } else if ("VOUCHER".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.voucher WHERE kode_voucher = ?")) {
                        ps.setString(1, b.key);
                        ps.executeUpdate();
                    }
                } else if ("TRANSAKSI".equals(b.category)) {
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.item_pesanan WHERE id_transaksi = ?")) {
                        ps.setString(1, b.key);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.struk WHERE id_transaksi = ?")) {
                        ps.setString(1, b.key);
                        ps.executeUpdate();
                    }
                }
            });
        } catch (Exception ignored) {
        }
    }
}