package main.java.database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import main.java.model.Menu;
import main.java.model.Pelanggan;
import main.java.model.Voucher;

public class VoucherDAO extends BaseDAO {
    private static final AtomicBoolean OWNER_COLUMN_CHECKED = new AtomicBoolean(false);

    private static final String BASE_VOUCHER_SELECT = "SELECT v.kode_voucher, v.is_used, v.id_pelanggan, "
            + "m.id, m.nama AS menu_nama, m.harga, m.deskripsi, m.status_tersedia, "
            + "ms.kategori, mp.daftar_menu, "
            + "p.nama, p.password, p.no_meja, p.poin, p.akumulasi_poin "
            + "FROM public.voucher v "
            + "JOIN public.menu m ON UPPER(v.id_menu) = UPPER(m.id) "
            + "LEFT JOIN public.menu_satuan ms ON m.id = ms.id_menu "
            + "LEFT JOIN public.menu_paket mp ON m.id = mp.id_menu "
            + "LEFT JOIN public.pelanggan p ON UPPER(v.id_pelanggan) = UPPER(p.id_pelanggan) ";

    public static final class VoucherUpdateEntry {
        private final String kodeVoucher;
        private final String newIdMenu;

        public VoucherUpdateEntry(String kodeVoucher, String newIdMenu) {
            this.kodeVoucher = kodeVoucher;
            this.newIdMenu = newIdMenu;
        }

        public String getKodeVoucher() {
            return kodeVoucher;
        }

        public String getNewIdMenu() {
            return newIdMenu;
        }
    }

    public void ensureOwnerColumn() {
        if (!OWNER_COLUMN_CHECKED.compareAndSet(false, true)) {
            return;
        }
        try {
            executeUpdate(conn -> {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("ALTER TABLE public.voucher ADD COLUMN IF NOT EXISTS id_pelanggan character varying(32)");
                }
            });
        } catch (Exception ignored) {
        }
    }

    public List<Voucher> getAllVouchers() throws SQLException {
        return executeQuery(conn -> {
            List<Voucher> list = new ArrayList<>();
            String sql = BASE_VOUCHER_SELECT + "ORDER BY v.kode_voucher ASC";
            try (Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(mapVoucher(rs));
                }
            }
            return list;
        });
    }

    public List<Voucher> getVouchersByMember(String idPelanggan) throws SQLException {
        if (idPelanggan == null || idPelanggan.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return executeQuery(conn -> {
            List<Voucher> list = new ArrayList<>();
            String sql = BASE_VOUCHER_SELECT
                    + "WHERE UPPER(TRIM(COALESCE(v.id_pelanggan, ''))) = UPPER(?) "
                    + "ORDER BY v.kode_voucher ASC";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, idPelanggan.trim());
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapVoucher(rs));
                    }
                }
            }
            return list;
        });
    }

    public Voucher findAvailableByKode(String kodeVoucher) throws SQLException {
        return executeQuery(conn -> {
            String sql = BASE_VOUCHER_SELECT
                    + "WHERE UPPER(v.kode_voucher) = UPPER(?) AND COALESCE(v.is_used, false) = false";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, kodeVoucher.trim());
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        return mapVoucher(rs);
                    }
                }
            }
            return null;
        });
    }

    public void saveVoucher(Voucher v) throws SQLException {
        executeUpdate(conn -> {
            String sql = "INSERT INTO public.voucher (kode_voucher, id_menu, is_used, id_pelanggan) VALUES (?, ?, ?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, v.getKodeVoucher());
                pstmt.setString(2, v.getMenu().getId());
                pstmt.setBoolean(3, v.getIsUsed());
                setNullableString(pstmt, 4, v.getIdPelanggan());
                pstmt.executeUpdate();
            }
        });
    }

    public void updateVoucherMenu(String kodeVoucher, String newIdMenu) throws SQLException {
        executeUpdate(conn -> {
            String sql = "UPDATE public.voucher SET id_menu = ? WHERE kode_voucher = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, newIdMenu);
                pstmt.setString(2, kodeVoucher);
                pstmt.executeUpdate();
            }
        });
    }

    public void saveAndUpdateVouchers(List<Voucher> toInsert, List<VoucherUpdateEntry> toUpdate) throws SQLException {
        if ((toInsert == null || toInsert.isEmpty()) && (toUpdate == null || toUpdate.isEmpty())) {
            return;
        }
        executeInTransaction(conn -> {
            if (toInsert != null && !toInsert.isEmpty()) {
                String insertSql = "INSERT INTO public.voucher (kode_voucher, id_menu, is_used, id_pelanggan) VALUES (?, ?, ?, ?)";
                try (PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
                    for (Voucher v : toInsert) {
                        pstmt.setString(1, v.getKodeVoucher());
                        pstmt.setString(2, v.getMenu().getId());
                        pstmt.setBoolean(3, v.getIsUsed());
                        setNullableString(pstmt, 4, v.getIdPelanggan());
                        pstmt.addBatch();
                    }
                    pstmt.executeBatch();
                }
            }
            if (toUpdate != null && !toUpdate.isEmpty()) {
                String updateSql = "UPDATE public.voucher SET id_menu = ? WHERE kode_voucher = ?";
                try (PreparedStatement pstmt = conn.prepareStatement(updateSql)) {
                    for (VoucherUpdateEntry entry : toUpdate) {
                        pstmt.setString(1, entry.getNewIdMenu());
                        pstmt.setString(2, entry.getKodeVoucher());
                        pstmt.addBatch();
                    }
                    pstmt.executeBatch();
                }
            }
        });
    }

    public void tukarPoinKeVoucher(Pelanggan member, int poinDitukar, Voucher voucherBaru) throws SQLException {
        boolean isValidMember = member != null && member.isMember();
        int sisaPoin = member != null ? member.getPoin() - poinDitukar : 0;

        executeInTransaction(conn -> {
            if (isValidMember && poinDitukar > 0) {
                String updatePoinSql = "UPDATE public.pelanggan SET poin = ? WHERE id_pelanggan = ?";
                try (PreparedStatement pstmt1 = conn.prepareStatement(updatePoinSql)) {
                    pstmt1.setInt(1, sisaPoin);
                    pstmt1.setString(2, member.getIdPelanggan());
                    pstmt1.executeUpdate();
                }
            }

            String insertVoucherSql = "INSERT INTO public.voucher (kode_voucher, id_menu, is_used, id_pelanggan) VALUES (?, ?, ?, ?)";
            try (PreparedStatement pstmt2 = conn.prepareStatement(insertVoucherSql)) {
                pstmt2.setString(1, voucherBaru.getKodeVoucher());
                pstmt2.setString(2, voucherBaru.getMenu().getId());
                pstmt2.setBoolean(3, false);

                String idPel = voucherBaru.getIdPelanggan();
                if ((idPel == null || idPel.trim().isEmpty() || "-".equals(idPel.trim())) && isValidMember) {
                    idPel = member.getIdPelanggan().trim();
                }
                setNullableString(pstmt2, 4, idPel);
                pstmt2.executeUpdate();
            }
        });

        if (isValidMember && poinDitukar > 0) {
            member.setPoin(sisaPoin);
        }
    }

    public void deleteVoucher(String kodeVoucher) throws SQLException {
        executeUpdate(conn -> {
            String sql = "DELETE FROM public.voucher WHERE kode_voucher = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, kodeVoucher);
                pstmt.executeUpdate();
            }
        });
    }

    private Voucher mapVoucher(ResultSet rs) throws SQLException {
        Menu menu = MenuDAO.mapMenu(rs, "id", "menu_nama");
        return new Voucher(
                rs.getString("kode_voucher"),
                menu,
                rs.getBoolean("is_used"),
                mapPemilik(rs));
    }

    private Pelanggan mapPemilik(ResultSet rs) throws SQLException {
        String idPelanggan = rs.getString("id_pelanggan");
        if (idPelanggan == null || idPelanggan.trim().isEmpty()) {
            return null;
        }
        String namaPel = rs.getString("nama");
        if (namaPel != null) {
            return new Pelanggan(
                    idPelanggan,
                    namaPel,
                    rs.getString("password"),
                    rs.getInt("no_meja"),
                    rs.getInt("poin"),
                    rs.getInt("akumulasi_poin"));
        }
        return new Pelanggan(idPelanggan, "", 0, 0);
    }
}