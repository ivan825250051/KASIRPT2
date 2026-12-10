package main.java.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import main.java.model.ItemPesanan;
import main.java.model.Kasir;
import main.java.model.Menu;
import main.java.model.MenuSatuan;
import main.java.model.Pelanggan;
import main.java.model.Struk;
import main.java.util.FormatUtil;

public class StrukDAO extends BaseDAO {
    private static final AtomicBoolean SUDAH_DIAMBIL_COLUMN_CHECKED = new AtomicBoolean(false);

    private static final String BASE_STRUK_SELECT = "SELECT id_transaksi, waktu, username_kasir, id_pelanggan, "
            + "nama_pelanggan, no_meja, is_member, total_harga, poin_didapat, "
            + "COALESCE(sudah_diambil, false) AS sudah_diambil "
            + "FROM public.struk ";

    public void ensureSudahDiambilColumn() {
        if (!SUDAH_DIAMBIL_COLUMN_CHECKED.compareAndSet(false, true)) {
            return;
        }
        Thread t = new Thread(() -> {
            try {
                executeUpdate(conn -> {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("ALTER TABLE public.struk ADD COLUMN IF NOT EXISTS sudah_diambil boolean DEFAULT false");
                    }
                });
            } catch (Exception ignored) {
            }
        }, "RockPizza-EnsureStrukColumn");
        t.setDaemon(true);
        t.start();
    }

    public void simpanStruk(Struk struk, List<String> kodeVouchers) throws SQLException {
        boolean isMember = struk.isPelangganMember();
        int newPoin = isMember ? struk.getPelanggan().getPoin() + struk.getPoinDidapat() : 0;
        int newAkumulasi = isMember ? struk.getPelanggan().getAkumulasiPoin() + struk.getPoinDidapat() : 0;

        executeInTransaction(conn -> {
            if (kodeVouchers != null && !kodeVouchers.isEmpty()) {
                Set<String> uniqueVouchers = new LinkedHashSet<>();
                for (String kode : kodeVouchers) {
                    if (kode != null && !kode.trim().isEmpty()) {
                        uniqueVouchers.add(kode.trim().toUpperCase());
                    }
                }
                String sqlClaimVoucher = "UPDATE public.voucher SET is_used = true "
                        + "WHERE UPPER(kode_voucher) = UPPER(?) AND COALESCE(is_used, false) = false";
                try (PreparedStatement pstmtVoucher = conn.prepareStatement(sqlClaimVoucher)) {
                    for (String kode : uniqueVouchers) {
                        pstmtVoucher.setString(1, kode);
                        if (pstmtVoucher.executeUpdate() == 0) {
                            throw new SQLException("Voucher " + kode + " sudah digunakan atau tidak valid!");
                        }
                    }
                }
            }

            String sqlStruk = "INSERT INTO public.struk (id_transaksi, waktu, username_kasir, id_pelanggan, "
                    + "nama_pelanggan, no_meja, is_member, total_harga, poin_didapat) "
                    + "VALUES (?, CURRENT_TIMESTAMP, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sqlStruk)) {
                pstmt.setString(1, struk.getIdTransaksi());
                pstmt.setString(2, struk.getKasir().getUsername());
                setNullableString(pstmt, 3, isMember ? struk.getPelanggan().getIdPelanggan() : null);
                pstmt.setString(4, struk.getPelanggan().getNama());
                pstmt.setInt(5, struk.getPelanggan().getNoMeja());
                pstmt.setBoolean(6, isMember);
                pstmt.setDouble(7, struk.getTotalHarga());
                pstmt.setInt(8, struk.getPoinDidapat());
                pstmt.executeUpdate();
            }

            String sqlItem = "INSERT INTO public.item_pesanan (id_transaksi, id_menu, nama_menu, harga_satuan, jumlah, subtotal) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement pstmtItem = conn.prepareStatement(sqlItem)) {
                for (ItemPesanan item : struk.getDaftarPesanan()) {
                    pstmtItem.setString(1, struk.getIdTransaksi());
                    pstmtItem.setString(2, item.getMenu().getId());
                    pstmtItem.setString(3, item.getNamaMenu());
                    pstmtItem.setDouble(4, item.getHargaSatuan());
                    pstmtItem.setInt(5, item.getJumlah());
                    pstmtItem.setDouble(6, item.getSubtotal());
                    pstmtItem.addBatch();
                }
                pstmtItem.executeBatch();
            }

            if (isMember) {
                String sqlUpdateMember = "UPDATE public.pelanggan SET no_meja = ?, poin = ?, akumulasi_poin = ? WHERE id_pelanggan = ?";
                try (PreparedStatement pstmtMember = conn.prepareStatement(sqlUpdateMember)) {
                    setNullablePositiveInt(pstmtMember, 1, struk.getPelanggan().getNoMeja());
                    pstmtMember.setInt(2, newPoin);
                    pstmtMember.setInt(3, newAkumulasi);
                    pstmtMember.setString(4, struk.getPelanggan().getIdPelanggan());
                    pstmtMember.executeUpdate();
                }
            }
        });

        // Terapkan poin ke objek Pelanggan di memori hanya setelah commit DB berhasil
        struk.terapkanPoinKePelanggan();
    }

    public List<Struk> getAllStruk() throws SQLException {
        return executeQuery(conn -> {
            Map<String, List<ItemPesanan>> itemsByTransaksi = loadItemsGrouped(conn, null, null);
            List<Struk> listStruk = new ArrayList<>();
            String sql = BASE_STRUK_SELECT + "ORDER BY waktu DESC";
            try (Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery(sql)) {
                while (rs.next()) {
                    listStruk.add(mapStruk(rs, itemsByTransaksi));
                }
            }
            return listStruk;
        });
    }

    public List<Struk> getStrukByMember(String idPelanggan) throws SQLException {
        if (idPelanggan == null || idPelanggan.trim().isEmpty()) {
            return new ArrayList<>();
        }
        String cleanId = idPelanggan.trim();
        return executeQuery(conn -> {
            String whereClause = "WHERE UPPER(TRIM(COALESCE(s.id_pelanggan, ''))) = UPPER(?) ";
            Map<String, List<ItemPesanan>> itemsByTransaksi = loadItemsGrouped(conn, whereClause, cleanId);
            List<Struk> listStruk = new ArrayList<>();
            String sql = BASE_STRUK_SELECT
                    + "WHERE UPPER(TRIM(COALESCE(id_pelanggan, ''))) = UPPER(?) ORDER BY waktu DESC";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, cleanId);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        listStruk.add(mapStruk(rs, itemsByTransaksi));
                    }
                }
            }
            return listStruk;
        });
    }

    public List<Struk> getStrukByKasir(String usernameKasir) throws SQLException {
        if (usernameKasir == null || usernameKasir.trim().isEmpty()) {
            return getAllStruk();
        }
        String cleanUser = usernameKasir.trim();
        return executeQuery(conn -> {
            String whereClause = "WHERE LOWER(TRIM(COALESCE(s.username_kasir, ''))) = LOWER(?) ";
            Map<String, List<ItemPesanan>> itemsByTransaksi = loadItemsGrouped(conn, whereClause, cleanUser);
            List<Struk> listStruk = new ArrayList<>();
            String sql = BASE_STRUK_SELECT
                    + "WHERE LOWER(TRIM(COALESCE(username_kasir, ''))) = LOWER(?) ORDER BY waktu DESC";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, cleanUser);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        listStruk.add(mapStruk(rs, itemsByTransaksi));
                    }
                }
            }
            return listStruk;
        });
    }

    public void updateSudahDiambil(String idTransaksi, boolean sudahDiambil) throws SQLException {
        executeUpdate(conn -> {
            String sql = "UPDATE public.struk SET sudah_diambil = ? WHERE id_transaksi = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setBoolean(1, sudahDiambil);
                pstmt.setString(2, idTransaksi);
                pstmt.executeUpdate();
            }
        });
    }

    public void deleteStruk(String idTransaksi) throws SQLException {
        executeInTransaction(conn -> {
            try (PreparedStatement psItem = conn.prepareStatement(
                    "DELETE FROM public.item_pesanan WHERE id_transaksi = ?")) {
                psItem.setString(1, idTransaksi);
                psItem.executeUpdate();
            }
            try (PreparedStatement psStruk = conn.prepareStatement(
                    "DELETE FROM public.struk WHERE id_transaksi = ?")) {
                psStruk.setString(1, idTransaksi);
                psStruk.executeUpdate();
            }
        });
    }

    private Struk mapStruk(ResultSet rs, Map<String, List<ItemPesanan>> itemsByTransaksi) throws SQLException {
        String idTrx = rs.getString("id_transaksi");
        Timestamp ts = rs.getTimestamp("waktu");
        String waktuStr = ts != null ? ts.toLocalDateTime().format(FormatUtil.WAKTU_FORMATTER) : "-";
        Kasir kasir = new Kasir(rs.getString("username_kasir"));

        String idPelDb = rs.getString("id_pelanggan");
        String idPelValid = (idPelDb != null && !idPelDb.trim().isEmpty() && !"-".equals(idPelDb.trim()))
                ? idPelDb.trim()
                : "-";
        Pelanggan pelanggan = new Pelanggan(
                idPelValid,
                rs.getString("nama_pelanggan"),
                rs.getInt("no_meja"),
                0,
                0);

        double total = rs.getDouble("total_harga");
        int poin = rs.getInt("poin_didapat");
        boolean sudahDiambil = rs.getBoolean("sudah_diambil");

        List<ItemPesanan> items = itemsByTransaksi.getOrDefault(idTrx, new ArrayList<>());
        return new Struk(idTrx, waktuStr, kasir, pelanggan, items, total, poin, sudahDiambil);
    }

    private Map<String, List<ItemPesanan>> loadItemsGrouped(Connection conn, String whereClause, String filterParam)
            throws SQLException {
        Map<String, List<ItemPesanan>> grouped = new HashMap<>();
        String sql;
        if (whereClause != null && filterParam != null) {
            sql = "SELECT i.id_transaksi, i.id_menu, i.nama_menu, i.harga_satuan, i.jumlah "
                    + "FROM public.item_pesanan i "
                    + "JOIN public.struk s ON i.id_transaksi = s.id_transaksi "
                    + whereClause
                    + "ORDER BY i.id_item ASC";
        } else {
            sql = "SELECT id_transaksi, id_menu, nama_menu, harga_satuan, jumlah "
                    + "FROM public.item_pesanan ORDER BY id_item ASC";
        }

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            if (whereClause != null && filterParam != null) {
                pstmt.setString(1, filterParam);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    String idTrx = rs.getString("id_transaksi");
                    Menu m = new MenuSatuan(
                            rs.getString("id_menu"),
                            rs.getString("nama_menu"),
                            (float) rs.getDouble("harga_satuan"),
                            "",
                            "",
                            true);
                    grouped.computeIfAbsent(idTrx, k -> new ArrayList<>())
                            .add(new ItemPesanan(m, rs.getInt("jumlah")));
                }
            }
        }
        return grouped;
    }
}