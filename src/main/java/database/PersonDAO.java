package main.java.database;

import java.io.File;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import main.java.model.Kasir;
import main.java.model.Pelanggan;
import main.java.util.FormatUtil;
import main.java.util.PasswordHelper;

public class PersonDAO extends BaseDAO {
    private static Process logoutWatchdogProcess;

    public static final class MemberUpdateEntry {
        private final Pelanggan pelanggan;
        private final String oldId;

        public MemberUpdateEntry(Pelanggan pelanggan, String oldId) {
            this.pelanggan = pelanggan;
            this.oldId = oldId;
        }

        public Pelanggan getPelanggan() {
            return pelanggan;
        }

        public String getOldId() {
            return oldId;
        }
    }

    public static final class KasirUpdateEntry {
        private final Kasir kasir;
        private final String oldUsername;

        public KasirUpdateEntry(Kasir kasir, String oldUsername) {
            this.kasir = kasir;
            this.oldUsername = oldUsername;
        }

        public Kasir getKasir() {
            return kasir;
        }

        public String getOldUsername() {
            return oldUsername;
        }
    }

    public static synchronized void startLogoutWatchdog(String username) {
        stopLogoutWatchdog();
        if (username == null || username.trim().isEmpty()) {
            return;
        }
        try {
            long currentPid = ProcessHandle.current().pid();
            String binDir = System.getProperty("java.home") + File.separator + "bin" + File.separator;
            String javaBin = new File(binDir + "javaw.exe").exists() ? binDir + "javaw.exe" : binDir + "java";
            String classpath = System.getProperty("java.class.path");

            ProcessBuilder pb = new ProcessBuilder(
                    javaBin, "-cp", classpath, "main.java.database.PersonDAO",
                    String.valueOf(currentPid), username.trim());
            pb.redirectErrorStream(true);
            logoutWatchdogProcess = pb.start();
        } catch (Exception ignored) {
        }
    }

    public static synchronized void stopLogoutWatchdog() {
        if (logoutWatchdogProcess != null && logoutWatchdogProcess.isAlive()) {
            logoutWatchdogProcess.destroyForcibly();
            logoutWatchdogProcess = null;
        }
    }

    public static void main(String[] args) {
        if (args.length >= 2) {
            try {
                long parentPid = Long.parseLong(args[0]);
                String username = args[1];
                ProcessHandle.of(parentPid).ifPresent(ph -> ph.onExit().join());
                new PersonDAO().updateStatusLoginKasir(username, false);
            } catch (Exception ignored) {
            }
        }
    }

    public Kasir verifikasiLogin(String usernameInput, String passwordInput) throws SQLException {
        return executeQuery(conn -> {
            Kasir kasir = null;
            boolean alreadyOnline = false;
            String sql = "SELECT username, password, COALESCE(status_login, false) AS status_login, is_pengelola "
                    + "FROM public.kasir WHERE LOWER(username) = LOWER(?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, usernameInput.trim());
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        String dbPass = rs.getString("password");
                        if (PasswordHelper.verify(passwordInput.trim(), dbPass)) {
                            alreadyOnline = rs.getBoolean("status_login");
                            kasir = new Kasir(
                                    rs.getString("username"),
                                    dbPass,
                                    true,
                                    rs.getBoolean("is_pengelola"));
                            kasir.prosesLogin();
                        }
                    }
                }
            }
            if (kasir != null) {
                if (alreadyOnline) {
                    throw new IllegalStateException(
                            "Akun '" + kasir.getUsername() + "' sedang aktif di perangkat lain!");
                }
                String updateSql = "UPDATE public.kasir SET status_login = true "
                        + "WHERE LOWER(username) = LOWER(?) AND COALESCE(status_login, false) = false";
                try (PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {
                    updateStmt.setString(1, kasir.getUsername().trim());
                    if (updateStmt.executeUpdate() == 0) {
                        throw new IllegalStateException(
                                "Akun '" + kasir.getUsername() + "' sedang aktif di perangkat lain!");
                    }
                }
            }
            return kasir;
        });
    }

    public boolean verifikasiPengelola(String usernamePengelola, String passwordPengelola) throws SQLException {
        return executeQuery(conn -> {
            String sql = "SELECT password "
                    + "FROM public.kasir WHERE LOWER(username) = LOWER(?) AND is_pengelola = true";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, usernamePengelola.trim());
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        String dbPass = rs.getString("password");
                        return PasswordHelper.verify(passwordPengelola.trim(), dbPass);
                    }
                }
            }
            return false;
        });
    }

    public Pelanggan verifikasiLoginMember(String idMemberInput, String passwordInput) throws SQLException {
        return executeQuery(conn -> {
            String sql = "SELECT id_pelanggan, nama, password, no_meja, poin, akumulasi_poin "
                    + "FROM public.pelanggan WHERE UPPER(id_pelanggan) = UPPER(?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, idMemberInput.trim());
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        String dbPass = rs.getString("password");
                        if (PasswordHelper.verify(passwordInput.trim(), dbPass)) {
                            Pelanggan p = mapPelanggan(rs);
                            p.prosesLogin();
                            return p;
                        }
                    }
                }
            }
            return null;
        });
    }

    public void updateStatusLoginKasir(String username, boolean status) throws SQLException {
        executeUpdate(conn -> {
            String sql = "UPDATE public.kasir SET status_login = ? WHERE LOWER(username) = LOWER(?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setBoolean(1, status);
                pstmt.setString(2, username.trim());
                pstmt.executeUpdate();
            }
        });
    }

    public List<Kasir> getAllKasir() throws SQLException {
        return executeQuery(conn -> {
            List<Kasir> list = new ArrayList<>();
            String sql = "SELECT username, password, status_login, is_pengelola "
                    + "FROM public.kasir WHERE is_pengelola = false ORDER BY username ASC";
            try (Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(mapKasir(rs));
                }
            }
            return list;
        });
    }

    public void saveKasir(Kasir kasir) throws SQLException {
        executeUpdate(conn -> {
            String sql = "INSERT INTO public.kasir (username, password, status_login, is_pengelola) VALUES (?, ?, false, false)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, kasir.getUsername());
                pstmt.setString(2, kasir.getPassword());
                pstmt.executeUpdate();
            }
        });
    }

    public void updateKasir(Kasir kasir, String oldUsername) throws SQLException {
        executeUpdate(conn -> {
            String sql = "UPDATE public.kasir SET username = ?, password = ? WHERE username = ? AND is_pengelola = false";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, kasir.getUsername());
                pstmt.setString(2, kasir.getPassword());
                pstmt.setString(3, oldUsername);
                pstmt.executeUpdate();
            }
        });
    }

    public void saveAndUpdateKasir(List<Kasir> toInsert, List<KasirUpdateEntry> toUpdate) throws SQLException {
        if ((toInsert == null || toInsert.isEmpty()) && (toUpdate == null || toUpdate.isEmpty())) {
            return;
        }
        executeInTransaction(conn -> {
            if (toInsert != null && !toInsert.isEmpty()) {
                String insertSql = "INSERT INTO public.kasir (username, password, status_login, is_pengelola) VALUES (?, ?, false, false)";
                try (PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
                    for (Kasir k : toInsert) {
                        pstmt.setString(1, k.getUsername());
                        pstmt.setString(2, k.getPassword());
                        pstmt.addBatch();
                    }
                    pstmt.executeBatch();
                }
            }
            if (toUpdate != null && !toUpdate.isEmpty()) {
                String updateSql = "UPDATE public.kasir SET username = ?, password = ? WHERE username = ? AND is_pengelola = false";
                try (PreparedStatement pstmt = conn.prepareStatement(updateSql)) {
                    for (KasirUpdateEntry entry : toUpdate) {
                        pstmt.setString(1, entry.getKasir().getUsername());
                        pstmt.setString(2, entry.getKasir().getPassword());
                        pstmt.setString(3, entry.getOldUsername());
                        pstmt.addBatch();
                    }
                    pstmt.executeBatch();
                }
            }
        });
    }

    public void deleteKasir(String username) throws SQLException {
        executeUpdate(conn -> {
            String sql = "DELETE FROM public.kasir WHERE username = ? AND is_pengelola = false";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, username);
                pstmt.executeUpdate();
            }
        });
    }

    public List<Pelanggan> getAllMember() throws SQLException {
        return executeQuery(conn -> {
            List<Pelanggan> list = new ArrayList<>();
            String sql = "SELECT id_pelanggan, nama, password, no_meja, poin, akumulasi_poin "
                    + "FROM public.pelanggan ORDER BY id_pelanggan ASC";
            try (Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery(sql)) {
                while (rs.next()) {
                    list.add(mapPelanggan(rs));
                }
            }
            return list;
        });
    }

    public Pelanggan cariMember(String idMemberCari) throws SQLException {
        return executeQuery(conn -> {
            String sql = "SELECT id_pelanggan, nama, password, no_meja, poin, akumulasi_poin "
                    + "FROM public.pelanggan WHERE UPPER(id_pelanggan) = UPPER(?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, idMemberCari.trim());
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        return mapPelanggan(rs);
                    }
                }
            }
            return null;
        });
    }

    public String generateMemberId() throws SQLException {
        return executeQuery(conn -> {
            String sql = "SELECT COALESCE(MAX(CAST("
                    + "NULLIF(regexp_replace(SUBSTRING(UPPER(TRIM(id_pelanggan)) FROM 5), '[^0-9]', '', 'g'), '') "
                    + "AS BIGINT)), 0) AS max_num "
                    + "FROM public.pelanggan "
                    + "WHERE UPPER(TRIM(id_pelanggan)) LIKE 'MBR-%'";
            long maxNum = 0;
            try (Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery(sql)) {
                if (rs.next()) {
                    maxNum = rs.getLong("max_num");
                }
            }
            return String.format("%s%04d", FormatUtil.MEMBER_PREFIX, maxNum + 1);
        });
    }

    public void saveMember(Pelanggan p) throws SQLException {
        executeUpdate(conn -> {
            String sql = "INSERT INTO public.pelanggan (id_pelanggan, nama, password, no_meja, poin, akumulasi_poin) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, p.getIdPelanggan());
                pstmt.setString(2, p.getNama());
                pstmt.setString(3, p.getPassword());
                setNullablePositiveInt(pstmt, 4, p.getNoMeja());
                pstmt.setInt(5, p.getPoin());
                pstmt.setInt(6, p.getAkumulasiPoin());
                pstmt.executeUpdate();
            }
        });
    }

    public void updateMember(Pelanggan p, String oldId) throws SQLException {
        executeUpdate(conn -> {
            String sql = "UPDATE public.pelanggan SET id_pelanggan = ?, nama = ?, password = ?, "
                    + "no_meja = ?, poin = ?, akumulasi_poin = ? WHERE id_pelanggan = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, p.getIdPelanggan());
                pstmt.setString(2, p.getNama());
                pstmt.setString(3, p.getPassword());
                setNullablePositiveInt(pstmt, 4, p.getNoMeja());
                pstmt.setInt(5, p.getPoin());
                pstmt.setInt(6, p.getAkumulasiPoin());
                pstmt.setString(7, oldId);
                pstmt.executeUpdate();
            }
        });
    }

    public void saveAndUpdateMembers(List<Pelanggan> toInsert, List<MemberUpdateEntry> toUpdate) throws SQLException {
        if ((toInsert == null || toInsert.isEmpty()) && (toUpdate == null || toUpdate.isEmpty())) {
            return;
        }
        executeInTransaction(conn -> {
            if (toInsert != null && !toInsert.isEmpty()) {
                String insertSql = "INSERT INTO public.pelanggan (id_pelanggan, nama, password, no_meja, poin, akumulasi_poin) "
                        + "VALUES (?, ?, ?, ?, ?, ?)";
                try (PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
                    for (Pelanggan p : toInsert) {
                        pstmt.setString(1, p.getIdPelanggan());
                        pstmt.setString(2, p.getNama());
                        pstmt.setString(3, p.getPassword());
                        setNullablePositiveInt(pstmt, 4, p.getNoMeja());
                        pstmt.setInt(5, p.getPoin());
                        pstmt.setInt(6, p.getAkumulasiPoin());
                        pstmt.addBatch();
                    }
                    pstmt.executeBatch();
                }
            }
            if (toUpdate != null && !toUpdate.isEmpty()) {
                String updateSql = "UPDATE public.pelanggan SET id_pelanggan = ?, nama = ?, password = ?, "
                        + "no_meja = ?, poin = ?, akumulasi_poin = ? WHERE id_pelanggan = ?";
                try (PreparedStatement pstmt = conn.prepareStatement(updateSql)) {
                    for (MemberUpdateEntry entry : toUpdate) {
                        Pelanggan p = entry.getPelanggan();
                        pstmt.setString(1, p.getIdPelanggan());
                        pstmt.setString(2, p.getNama());
                        pstmt.setString(3, p.getPassword());
                        setNullablePositiveInt(pstmt, 4, p.getNoMeja());
                        pstmt.setInt(5, p.getPoin());
                        pstmt.setInt(6, p.getAkumulasiPoin());
                        pstmt.setString(7, entry.getOldId());
                        pstmt.addBatch();
                    }
                    pstmt.executeBatch();
                }
            }
        });
    }

    public void deleteMember(String idPelanggan) throws SQLException {
        executeUpdate(conn -> {
            String sql = "DELETE FROM public.pelanggan WHERE id_pelanggan = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, idPelanggan);
                pstmt.executeUpdate();
            }
        });
    }

    private Kasir mapKasir(ResultSet rs) throws SQLException {
        return new Kasir(
                rs.getString("username"),
                rs.getString("password"),
                rs.getBoolean("status_login"),
                rs.getBoolean("is_pengelola"));
    }

    private Pelanggan mapPelanggan(ResultSet rs) throws SQLException {
        return new Pelanggan(
                rs.getString("id_pelanggan"),
                rs.getString("nama"),
                rs.getString("password"),
                rs.getInt("no_meja"),
                rs.getInt("poin"),
                rs.getInt("akumulasi_poin"));
    }
}