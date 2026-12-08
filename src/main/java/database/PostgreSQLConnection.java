package main.java.database;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class PostgreSQLConnection {
    //menyimpan alamat database PostgreSQL.
    private static final String URL = "jdbc:postgresql://aws-1-ap-southeast-1.pooler.supabase.com:5432/postgres?user=postgres.shbfmibdhhgfudpcookh&password=PBOserubangetLOH:3!";
    //menyimpan username untuk autentikasi koneksi database.
    private static final String USER = "postgres.shbfmibdhhgfudpcookh";
    //menyimpan password untuk autentikasi koneksi database.
    private static final String PASSWORD = "PBOserubangetLOH:3!";

     //menyimpan koneksi fisik langsung ke database PostgreSQL.
    private static Connection physicalConn;

    //menyimpan koneksi proxy yang digunakan oleh bagian lain aplikasi.
    private static Connection proxyConn;

    //mencatat waktu terakhir koneksi digunakan dalam bentuk milidetik.
    //volatile memastikan perubahan nilainya dapat terlihat oleh thread lain.
    private static volatile long lastActiveTime = 0;

    //membuat scheduler dengan satu thread untuk menjalankan pemeriksaan koneksi secara berkala.
    private static final ScheduledExecutorService KEEP_ALIVE_SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {

                //buat thread khusus untuk menjalankan proses Keep Alive.
                Thread t = new Thread(r, "Supabase-KeepAlive");

                //jadikan thread sebagai daemon agar tidak menghalangi aplikasi berhenti.
                t.setDaemon(true);

                //kembalikan thread yang sudah disiapkan.
                return t;
            });

    static {
        //mengutamakan penggunaan IPv4 saat aplikasi membuat koneksi jaringan.
        System.setProperty("java.net.preferIPv4Stack", "true");

        //jadwalkan pemeriksaan koneksi secara berulang.
        KEEP_ALIVE_SCHEDULER.scheduleAtFixedRate(() -> {

            //sinkronisasi agar pemeriksaan tidak bersamaan dengan proses perubahan koneksi.
            synchronized (PostgreSQLConnection.class) {

                //periksa apakah koneksi tersedia dan sudah tidak aktif lebih dari 25 detik.
                if (physicalConn != null && (System.currentTimeMillis() - lastActiveTime > 25_000)) {
                    try (Statement st = physicalConn.createStatement()) {

                        //kirim query sederhana untuk menjaga koneksi tetap aktif.
                        st.execute("SELECT 1");

                        //perbarui waktu aktivitas setelah query berhasil dijalankan.
                        lastActiveTime = System.currentTimeMillis();
                    } catch (SQLException e) {

                        //kalau pemeriksaan koneksi gagal, tutup dan kosongkan koneksi.
                        closePhysicalSilently();
                    }
                }
            }

        //mulai pemeriksaan setelah 35 detik, kemudian ulangi setiap 35 detik.
        }, 35, 35, TimeUnit.SECONDS);
    }

    public static synchronized Connection getConnection() throws SQLException {

        //ambil waktu saat fungsi dipanggil untuk membandingkan aktivitas koneksi.
        long now = System.currentTimeMillis();

        //kalau koneksi fisik masih tersedia dan aktivitas terakhir kurang dari 20 detik,
        //gunakan kembali koneksi proxy yang sudah ada.
        if (physicalConn != null && proxyConn != null && (now - lastActiveTime < 20_000)) {
            lastActiveTime = now;
            return proxyConn;
        }

        //periksa apakah koneksi belum tersedia atau sudah tidak dapat digunakan.
        if (physicalConn == null || !isConnectionAlive(physicalConn)) {

            //bersihkan koneksi lama sebelum membuat koneksi baru.
            closePhysicalSilently();

            //buat koneksi fisik baru ke database.
            physicalConn = openNewPhysicalConnection();

            //bungkus koneksi fisik dengan proxy agar penggunaannya dapat dikendalikan.
            proxyConn = buildReusableProxy(physicalConn);
        }

        //catat waktu aktivitas koneksi terbaru.
        lastActiveTime = System.currentTimeMillis();

        //kembalikan koneksi proxy untuk digunakan oleh bagian aplikasi lainnya.
        return proxyConn;
    }

    private static boolean isConnectionAlive(Connection c) {
        try {

            //pastikan objek koneksi tersedia, belum ditutup,
            //dan dinyatakan valid oleh database dalam batas 2 detik.
            return c != null && !c.isClosed() && c.isValid(2);
        } catch (SQLException e) {

            //kalau terjadi error saat pemeriksaan, anggap koneksi tidak aktif.
            return false;
        }
    }

    private static Connection openNewPhysicalConnection() throws SQLException {

        //buat Properties untuk menampung konfigurasi koneksi PostgreSQL.
        Properties props = new Properties();

        //masukkan username dan password untuk autentikasi database.
        props.setProperty("user", USER);
        props.setProperty("password", PASSWORD);

        //wajibkan penggunaan SSL saat terhubung ke database.
        props.setProperty("sslmode", "require");

        //tentukan SSL factory yang digunakan oleh driver PostgreSQL.
        props.setProperty("sslfactory", "org.postgresql.ssl.NonValidatingFactory");

        //aktifkan TCP Keep Alive untuk membantu mempertahankan koneksi jaringan.
        props.setProperty("tcpKeepAlive", "true");

        //batasi waktu tunggu saat mencoba membuat koneksi menjadi 8 detik.
        props.setProperty("connectTimeout", "8");

        //batasi waktu tunggu operasi jaringan menjadi 25 detik.
        props.setProperty("socketTimeout", "25");

        //nonaktifkan penggunaan prepared statement server-side setelah ambang tertentu.
        props.setProperty("prepareThreshold", "0");

        //aktifkan optimasi pengiriman beberapa INSERT dalam satu batch.
        props.setProperty("reWriteBatchedInserts", "true");

        //gunakan DriverManager untuk membuat dan mengembalikan koneksi fisik database.
        return DriverManager.getConnection(URL, props);
    }

    private static Connection buildReusableProxy(Connection target) {

        //buat InvocationHandler untuk mengatur pemanggilan method pada koneksi proxy.
        InvocationHandler handler = new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {

                //ambil nama method yang sedang dipanggil.
                String mName = method.getName();

                if ("close".equals(mName)) {

                    //abaikan close() dari try-with-resources agar koneksi fisik tetap hidup.
                    try {
                        if (!target.isClosed() && !target.getAutoCommit()) {
                            try {
                                target.rollback();
                            } catch (SQLException ignored) {}
                            target.setAutoCommit(true);
                        }
                    } catch (SQLException e) {
                        closePhysicalSilently();
                    }
                    return null;
                }

                if ("isClosed".equals(mName)) {

                    //proxy selalu melaporkan bahwa dirinya belum ditutup.
                    return false;
                }

                try {

                    //teruskan pemanggilan method ke koneksi fisik sebenarnya.
                    Object res = method.invoke(target, args);

                    //perbarui waktu aktivitas setelah operasi berhasil dijalankan.
                    lastActiveTime = System.currentTimeMillis();

                    //kembalikan hasil pemanggilan method tersebut.
                    return res;
                } catch (InvocationTargetException e) {

                    //ambil penyebab error asli dari pemanggilan method koneksi.
                    Throwable cause = e.getTargetException();

                    //kalau penyebabnya SQLException, tutup koneksi fisik agar dapat dibuat ulang.
                    if (cause instanceof SQLException) {
                        closePhysicalSilently();
                    }

                    //teruskan error asli ke pemanggil.
                    throw cause;
                }
            }
        };

        //buat objek proxy yang mengimplementasikan interface Connection.
        //semua pemanggilan method akan melewati InvocationHandler di atas.
        return (Connection) Proxy.newProxyInstance(
                PostgreSQLConnection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                handler
        );
    }

    private static synchronized void closePhysicalSilently() {

        //pastikan koneksi fisik tersedia sebelum mencoba menutupnya.
        if (physicalConn != null) {
            try {

                //tutup koneksi fisik secara langsung.
                physicalConn.close();
            } catch (Exception ignored) {}

            //kosongkan referensi koneksi fisik dan proxy.
            physicalConn = null;
            proxyConn = null;

            //reset waktu aktivitas agar koneksi berikutnya dibuat ulang.
            lastActiveTime = 0;
        }
    }
}