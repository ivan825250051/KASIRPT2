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
import java.util.concurrent.locks.ReentrantLock;

public class PostgreSQLConnection {
    private static final String DEFAULT_URL = "jdbc:postgresql://aws-1-ap-southeast-1.pooler.supabase.com:5432/postgres";
    private static final String DEFAULT_USER = "postgres.shbfmibdhhgfudpcookh";
    private static final String DEFAULT_PASSWORD = "PBOserubangetLOH:3!";

    private static final String URL = resolveConfig("ROCKPIZZA_DB_URL", DEFAULT_URL);
    private static final String USER = resolveConfig("ROCKPIZZA_DB_USER", DEFAULT_USER);
    private static final String PASSWORD = resolveConfig("ROCKPIZZA_DB_PASSWORD", DEFAULT_PASSWORD);

    private static final ReentrantLock CONNECTION_LOCK = new ReentrantLock(true);

    private static Connection physicalConn;
    private static Connection proxyConn;
    private static volatile long lastActiveTime = 0;

    @FunctionalInterface
    interface ConnectionWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    private static final ScheduledExecutorService KEEP_ALIVE_SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "Supabase-KeepAlive");
                t.setDaemon(true);
                return t;
            });

    static {
        System.setProperty("java.net.preferIPv4Stack", "true");

        KEEP_ALIVE_SCHEDULER.scheduleAtFixedRate(() -> {
            // Gunakan tryLock agar tidak menghambat query/transaksi yang sedang berjalan
            if (!CONNECTION_LOCK.tryLock()) {
                return;
            }
            try {
                if (physicalConn != null && (System.currentTimeMillis() - lastActiveTime > 25_000)) {
                    try (Statement st = physicalConn.createStatement()) {
                        st.execute("SELECT 1");
                        lastActiveTime = System.currentTimeMillis();
                    } catch (SQLException e) {
                        closePhysicalSilently();
                    }
                }
            } finally {
                CONNECTION_LOCK.unlock();
            }
        }, 35, 35, TimeUnit.SECONDS);
    }

    private static String resolveConfig(String envKey, String fallback) {
        String value = System.getenv(envKey);
        return (value != null && !value.trim().isEmpty()) ? value.trim() : fallback;
    }

    static <T> T withLockedConnection(ConnectionWork<T> work) throws SQLException {
        CONNECTION_LOCK.lock();
        try (Connection conn = getConnectionLocked()) {
            return work.execute(conn);
        } finally {
            CONNECTION_LOCK.unlock();
        }
    }

    public static Connection getConnection() throws SQLException {
        CONNECTION_LOCK.lock();
        try {
            return getConnectionLocked();
        } finally {
            CONNECTION_LOCK.unlock();
        }
    }

    private static Connection getConnectionLocked() throws SQLException {
        long now = System.currentTimeMillis();

        if (physicalConn != null && proxyConn != null && (now - lastActiveTime < 20_000)) {
            lastActiveTime = now;
            return proxyConn;
        }

        if (physicalConn == null || !isConnectionAlive(physicalConn)) {
            closePhysicalSilently();
            physicalConn = openNewPhysicalConnection();
            proxyConn = buildReusableProxy(physicalConn);
        }

        lastActiveTime = System.currentTimeMillis();
        return proxyConn;
    }

    private static boolean isConnectionAlive(Connection c) {
        try {
            return c != null && !c.isClosed() && c.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    private static Connection openNewPhysicalConnection() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", USER);
        props.setProperty("password", PASSWORD);
        props.setProperty("sslmode", "require");
        props.setProperty("sslfactory", "org.postgresql.ssl.NonValidatingFactory");
        props.setProperty("tcpKeepAlive", "true");
        props.setProperty("connectTimeout", "8");
        props.setProperty("socketTimeout", "25");
        props.setProperty("prepareThreshold", "0");
        props.setProperty("reWriteBatchedInserts", "true");
        return DriverManager.getConnection(URL, props);
    }

    private static Connection buildReusableProxy(Connection target) {
        InvocationHandler handler = new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                String mName = method.getName();

                if ("close".equals(mName)) {
                    try {
                        if (!target.isClosed() && !target.getAutoCommit()) {
                            try {
                                target.rollback();
                            } catch (SQLException ignored) {
                            }
                            target.setAutoCommit(true);
                        }
                    } catch (SQLException e) {
                        closePhysicalSilently();
                    }
                    return null;
                }

                if ("isClosed".equals(mName)) {
                    return false;
                }

                try {
                    Object res = method.invoke(target, args);
                    lastActiveTime = System.currentTimeMillis();
                    return res;
                } catch (InvocationTargetException e) {
                    Throwable cause = e.getTargetException();
                    if (cause instanceof SQLException) {
                        closePhysicalSilently();
                    }
                    throw cause;
                }
            }
        };

        return (Connection) Proxy.newProxyInstance(
                PostgreSQLConnection.class.getClassLoader(),
                new Class<?>[] { Connection.class },
                handler);
    }

    private static void closePhysicalSilently() {
        CONNECTION_LOCK.lock();
        try {
            if (physicalConn != null) {
                try {
                    physicalConn.close();
                } catch (Exception ignored) {
                }
                physicalConn = null;
                proxyConn = null;
                lastActiveTime = 0;
            }
        } finally {
            CONNECTION_LOCK.unlock();
        }
    }
}