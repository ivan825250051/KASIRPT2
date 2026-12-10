package main.java.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class UndoBackupDAO extends BaseDAO {

    public abstract static class RecordBackup {
        private final BackupCategory category;
        private final String key;
        private final boolean existedInDb;

        protected RecordBackup(BackupCategory category, String key, boolean existedInDb) {
            this.category = category;
            this.key = key;
            this.existedInDb = existedInDb;
        }

        public BackupCategory getCategory() {
            return category;
        }

        public String getKey() {
            return key;
        }

        public boolean existedInDb() {
            return existedInDb;
        }
    }

    private interface BackupStrategy<T extends RecordBackup> {
        T capture(Connection conn, String key) throws SQLException;

        void restore(Connection conn, T backup) throws SQLException;

        void delete(Connection conn, T backup) throws SQLException;
    }

    private static final class MenuBackup extends RecordBackup {
        final String nama;
        final float harga;
        final String deskripsi;
        final boolean status;
        final String satuanKategori;
        final String paketDaftar;

        MenuBackup(String key, boolean existedInDb, String nama, float harga, String deskripsi,
                boolean status, String satuanKategori, String paketDaftar) {
            super(BackupCategory.MENU, key, existedInDb);
            this.nama = nama;
            this.harga = harga;
            this.deskripsi = deskripsi;
            this.status = status;
            this.satuanKategori = satuanKategori;
            this.paketDaftar = paketDaftar;
        }
    }

    private static final class MemberBackup extends RecordBackup {
        final String nama;
        final String password;
        final int noMeja;
        final int poin;
        final int akumulasiPoin;

        MemberBackup(String key, boolean existedInDb, String nama, String password,
                int noMeja, int poin, int akumulasiPoin) {
            super(BackupCategory.MEMBER, key, existedInDb);
            this.nama = nama;
            this.password = password;
            this.noMeja = noMeja;
            this.poin = poin;
            this.akumulasiPoin = akumulasiPoin;
        }
    }

    private static final class KasirBackup extends RecordBackup {
        final String password;
        final boolean isPengelola;

        KasirBackup(String key, boolean existedInDb, String password, boolean isPengelola) {
            super(BackupCategory.KASIR, key, existedInDb);
            this.password = password;
            this.isPengelola = isPengelola;
        }
    }

    private static final class VoucherBackup extends RecordBackup {
        final String idMenu;
        final boolean isUsed;
        final String idPelanggan;

        VoucherBackup(String key, boolean existedInDb, String idMenu, boolean isUsed, String idPelanggan) {
            super(BackupCategory.VOUCHER, key, existedInDb);
            this.idMenu = idMenu;
            this.isUsed = isUsed;
            this.idPelanggan = idPelanggan;
        }
    }

    private static final class StrukItemSnapshot {
        final int idItem;
        final String idTransaksi;
        final String idMenu;
        final String namaMenu;
        final double hargaSatuan;
        final int jumlah;
        final double subtotal;

        StrukItemSnapshot(int idItem, String idTransaksi, String idMenu, String namaMenu,
                double hargaSatuan, int jumlah, double subtotal) {
            this.idItem = idItem;
            this.idTransaksi = idTransaksi;
            this.idMenu = idMenu;
            this.namaMenu = namaMenu;
            this.hargaSatuan = hargaSatuan;
            this.jumlah = jumlah;
            this.subtotal = subtotal;
        }
    }

    private static final class StrukBackup extends RecordBackup {
        final Timestamp waktu;
        final String kasir;
        final String idPelanggan;
        final String namaPelanggan;
        final int noMeja;
        final boolean isMember;
        final double totalHarga;
        final int poinDidapat;
        final boolean sudahDiambil;
        final List<StrukItemSnapshot> items;

        StrukBackup(String key, boolean existedInDb, Timestamp waktu, String kasir, String idPelanggan,
                String namaPelanggan, int noMeja, boolean isMember, double totalHarga, int poinDidapat,
                boolean sudahDiambil, List<StrukItemSnapshot> items) {
            super(BackupCategory.TRANSAKSI, key, existedInDb);
            this.waktu = waktu;
            this.kasir = kasir;
            this.idPelanggan = idPelanggan;
            this.namaPelanggan = namaPelanggan;
            this.noMeja = noMeja;
            this.isMember = isMember;
            this.totalHarga = totalHarga;
            this.poinDidapat = poinDidapat;
            this.sudahDiambil = sudahDiambil;
            this.items = items;
        }
    }

    private final Map<BackupCategory, BackupStrategy<? extends RecordBackup>> strategies = new EnumMap<>(
            BackupCategory.class);

    public UndoBackupDAO() {
        strategies.put(BackupCategory.MENU, new MenuBackupStrategy());
        strategies.put(BackupCategory.MEMBER, new MemberBackupStrategy());
        strategies.put(BackupCategory.KASIR, new KasirBackupStrategy());
        strategies.put(BackupCategory.VOUCHER, new VoucherBackupStrategy());
        strategies.put(BackupCategory.TRANSAKSI, new StrukBackupStrategy());
    }

    public RecordBackup captureBeforeDelete(BackupCategory category, String key) {
        if (category == null || key == null || key.trim().isEmpty()) {
            return null;
        }
        BackupStrategy<? extends RecordBackup> strategy = strategies.get(category);
        if (strategy == null) {
            return null;
        }
        String trimmedKey = key.trim();
        try {
            return executeQuery(conn -> strategy.capture(conn, trimmedKey));
        } catch (Exception ignored) {
            return null;
        }
    }

    public void restore(RecordBackup backup) {
        if (backup == null || !backup.existedInDb()) {
            return;
        }
        try {
            executeInTransaction(conn -> invokeRestore(conn, backup));
        } catch (Exception ignored) {
        }
    }

    public void delete(RecordBackup backup) {
        if (backup == null || !backup.existedInDb()) {
            return;
        }
        try {
            executeInTransaction(conn -> invokeDelete(conn, backup));
        } catch (Exception ignored) {
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends RecordBackup> void invokeRestore(Connection conn, RecordBackup backup) throws SQLException {
        BackupStrategy<T> strategy = (BackupStrategy<T>) strategies.get(backup.getCategory());
        if (strategy != null) {
            strategy.restore(conn, (T) backup);
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends RecordBackup> void invokeDelete(Connection conn, RecordBackup backup) throws SQLException {
        BackupStrategy<T> strategy = (BackupStrategy<T>) strategies.get(backup.getCategory());
        if (strategy != null) {
            strategy.delete(conn, (T) backup);
        }
    }

    private final class MenuBackupStrategy implements BackupStrategy<MenuBackup> {
        @Override
        public MenuBackup capture(Connection conn, String key) throws SQLException {
            String nama = null;
            float harga = 0f;
            String deskripsi = null;
            boolean status = false;
            boolean exists = false;

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT nama, harga, deskripsi, status_tersedia FROM public.menu WHERE id = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        exists = true;
                        nama = rs.getString("nama");
                        harga = rs.getFloat("harga");
                        deskripsi = rs.getString("deskripsi");
                        status = rs.getBoolean("status_tersedia");
                    }
                }
            }

            if (!exists) {
                return new MenuBackup(key, false, null, 0f, null, false, null, null);
            }

            String kategori = null;
            String daftarMenu = null;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT kategori FROM public.menu_satuan WHERE id_menu = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        kategori = rs.getString("kategori");
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT daftar_menu FROM public.menu_paket WHERE id_menu = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        daftarMenu = rs.getString("daftar_menu");
                    }
                }
            }
            return new MenuBackup(key, true, nama, harga, deskripsi, status, kategori, daftarMenu);
        }

        @Override
        public void restore(Connection conn, MenuBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO public.menu (id, nama, harga, deskripsi, status_tersedia) VALUES (?, ?, ?, ?, ?) ON CONFLICT (id) DO NOTHING")) {
                ps.setString(1, b.getKey());
                ps.setString(2, b.nama);
                ps.setFloat(3, b.harga);
                ps.setString(4, b.deskripsi);
                ps.setBoolean(5, b.status);
                ps.executeUpdate();
            }
            if (b.satuanKategori != null) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO public.menu_satuan (id_menu, kategori) VALUES (?, ?) ON CONFLICT (id_menu) DO NOTHING")) {
                    ps.setString(1, b.getKey());
                    ps.setString(2, b.satuanKategori);
                    ps.executeUpdate();
                }
            }
            if (b.paketDaftar != null) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO public.menu_paket (id_menu, daftar_menu) VALUES (?, ?) ON CONFLICT (id_menu) DO NOTHING")) {
                    ps.setString(1, b.getKey());
                    ps.setString(2, b.paketDaftar);
                    ps.executeUpdate();
                }
            }
        }

        @Override
        public void delete(Connection conn, MenuBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.menu WHERE id = ?")) {
                ps.setString(1, b.getKey());
                ps.executeUpdate();
            }
        }
    }

    private final class MemberBackupStrategy implements BackupStrategy<MemberBackup> {
        @Override
        public MemberBackup capture(Connection conn, String key) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT nama, password, no_meja, poin, akumulasi_poin FROM public.pelanggan WHERE id_pelanggan = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new MemberBackup(
                                key, true,
                                rs.getString("nama"),
                                rs.getString("password"),
                                rs.getInt("no_meja"),
                                rs.getInt("poin"),
                                rs.getInt("akumulasi_poin"));
                    }
                }
            }
            return new MemberBackup(key, false, null, null, 0, 0, 0);
        }

        @Override
        public void restore(Connection conn, MemberBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO public.pelanggan (id_pelanggan, nama, password, no_meja, poin, akumulasi_poin) VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (id_pelanggan) DO NOTHING")) {
                ps.setString(1, b.getKey());
                ps.setString(2, b.nama);
                ps.setString(3, b.password);
                setNullablePositiveInt(ps, 4, b.noMeja);
                ps.setInt(5, b.poin);
                ps.setInt(6, b.akumulasiPoin);
                ps.executeUpdate();
            }
        }

        @Override
        public void delete(Connection conn, MemberBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.pelanggan WHERE id_pelanggan = ?")) {
                ps.setString(1, b.getKey());
                ps.executeUpdate();
            }
        }
    }

    private final class KasirBackupStrategy implements BackupStrategy<KasirBackup> {
        @Override
        public KasirBackup capture(Connection conn, String key) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT password, is_pengelola FROM public.kasir WHERE username = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new KasirBackup(key, true, rs.getString("password"), rs.getBoolean("is_pengelola"));
                    }
                }
            }
            return new KasirBackup(key, false, null, false);
        }

        @Override
        public void restore(Connection conn, KasirBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO public.kasir (username, password, status_login, is_pengelola) VALUES (?, ?, ?, ?) ON CONFLICT (username) DO NOTHING")) {
                ps.setString(1, b.getKey());
                ps.setString(2, b.password);
                ps.setBoolean(3, false);
                ps.setBoolean(4, b.isPengelola);
                ps.executeUpdate();
            }
        }

        @Override
        public void delete(Connection conn, KasirBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.kasir WHERE username = ?")) {
                ps.setString(1, b.getKey());
                ps.executeUpdate();
            }
        }
    }

    private final class VoucherBackupStrategy implements BackupStrategy<VoucherBackup> {
        @Override
        public VoucherBackup capture(Connection conn, String key) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id_menu, is_used, id_pelanggan FROM public.voucher WHERE kode_voucher = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new VoucherBackup(
                                key, true,
                                rs.getString("id_menu"),
                                rs.getBoolean("is_used"),
                                rs.getString("id_pelanggan"));
                    }
                }
            }
            return new VoucherBackup(key, false, null, false, null);
        }

        @Override
        public void restore(Connection conn, VoucherBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO public.voucher (kode_voucher, id_menu, is_used, id_pelanggan) VALUES (?, ?, ?, ?) ON CONFLICT (kode_voucher) DO NOTHING")) {
                ps.setString(1, b.getKey());
                ps.setString(2, b.idMenu);
                ps.setBoolean(3, b.isUsed);
                setNullableString(ps, 4, b.idPelanggan);
                ps.executeUpdate();
            }
        }

        @Override
        public void delete(Connection conn, VoucherBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM public.voucher WHERE kode_voucher = ?")) {
                ps.setString(1, b.getKey());
                ps.executeUpdate();
            }
        }
    }

    private final class StrukBackupStrategy implements BackupStrategy<StrukBackup> {
        @Override
        public StrukBackup capture(Connection conn, String key) throws SQLException {
            Timestamp waktu = null;
            String kasir = null;
            String idPel = null;
            String namaPel = null;
            int noMeja = 0;
            boolean isMember = false;
            double totalHarga = 0;
            int poinDidapat = 0;
            boolean sudahDiambil = false;
            boolean exists = false;

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT waktu, username_kasir, id_pelanggan, nama_pelanggan, no_meja, is_member, "
                            + "total_harga, poin_didapat, COALESCE(sudah_diambil, false) AS diambil "
                            + "FROM public.struk WHERE id_transaksi = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        exists = true;
                        waktu = rs.getTimestamp("waktu");
                        kasir = rs.getString("username_kasir");
                        idPel = rs.getString("id_pelanggan");
                        namaPel = rs.getString("nama_pelanggan");
                        noMeja = rs.getInt("no_meja");
                        isMember = rs.getBoolean("is_member");
                        totalHarga = rs.getDouble("total_harga");
                        poinDidapat = rs.getInt("poin_didapat");
                        sudahDiambil = rs.getBoolean("diambil");
                    }
                }
            }

            List<StrukItemSnapshot> items = new ArrayList<>();
            if (exists) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id_item, id_transaksi, id_menu, nama_menu, harga_satuan, jumlah, subtotal "
                                + "FROM public.item_pesanan WHERE id_transaksi = ?")) {
                    ps.setString(1, key);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            items.add(new StrukItemSnapshot(
                                    rs.getInt("id_item"),
                                    rs.getString("id_transaksi"),
                                    rs.getString("id_menu"),
                                    rs.getString("nama_menu"),
                                    rs.getDouble("harga_satuan"),
                                    rs.getInt("jumlah"),
                                    rs.getDouble("subtotal")));
                        }
                    }
                }
            }

            return new StrukBackup(key, exists, waktu, kasir, idPel, namaPel, noMeja,
                    isMember, totalHarga, poinDidapat, sudahDiambil, items);
        }

        @Override
        public void restore(Connection conn, StrukBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO public.struk (id_transaksi, waktu, username_kasir, id_pelanggan, nama_pelanggan, no_meja, is_member, total_harga, poin_didapat, sudah_diambil) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id_transaksi) DO NOTHING")) {
                ps.setString(1, b.getKey());
                ps.setTimestamp(2, b.waktu);
                ps.setString(3, b.kasir);
                setNullableString(ps, 4, b.idPelanggan);
                ps.setString(5, b.namaPelanggan);
                ps.setInt(6, b.noMeja);
                ps.setBoolean(7, b.isMember);
                ps.setDouble(8, b.totalHarga);
                ps.setInt(9, b.poinDidapat);
                ps.setBoolean(10, b.sudahDiambil);
                ps.executeUpdate();
            }

            if (!b.items.isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO public.item_pesanan (id_item, id_transaksi, id_menu, nama_menu, harga_satuan, jumlah, subtotal) VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id_item) DO NOTHING")) {
                    for (StrukItemSnapshot item : b.items) {
                        ps.setInt(1, item.idItem);
                        ps.setString(2, item.idTransaksi);
                        ps.setString(3, item.idMenu);
                        ps.setString(4, item.namaMenu);
                        ps.setDouble(5, item.hargaSatuan);
                        ps.setInt(6, item.jumlah);
                        ps.setDouble(7, item.subtotal);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }
        }

        @Override
        public void delete(Connection conn, StrukBackup b) throws SQLException {
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM public.item_pesanan WHERE id_transaksi = ?")) {
                ps.setString(1, b.getKey());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM public.struk WHERE id_transaksi = ?")) {
                ps.setString(1, b.getKey());
                ps.executeUpdate();
            }
        }
    }
}