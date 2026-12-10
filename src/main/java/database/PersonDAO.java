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
import main.java.util.PasswordHelper;

public class PersonDAO extends BaseDAO {
    private static Process logoutWatchdogProcess;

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
            String sql = "SELECT id_pelanggan FROM public.pelanggan";
            int maxNum = 0;
            try (Statement stmt = conn.createStatement();
                    ResultSet rs = stmt.executeQuery(sql)) {
                while (rs.next()) {
                    String mid = rs.getString("id_pelanggan");
                    if (mid != null && mid.trim().toUpperCase().startsWith("MBR-")) {
                        try {
                            int n = Integer.parseInt(mid.trim().substring(4).replaceAll("[^0-9]", ""));
                            if (n > maxNum) {
                                maxNum = n;
                            }
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
            return String.format("MBR-%04d", maxNum + 1);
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