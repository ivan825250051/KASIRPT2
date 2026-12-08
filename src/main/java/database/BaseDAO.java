package main.java.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

public abstract class BaseDAO {
    @FunctionalInterface
    protected interface SqlConsumer {
        void accept(Connection conn) throws SQLException;
    }

    @FunctionalInterface
    protected interface SqlFunction<T> {
        T apply(Connection conn) throws SQLException;
    }

    protected Connection getConnection() throws SQLException {
        return PostgreSQLConnection.getConnection();
    }

    protected void executeUpdate(SqlConsumer action) throws SQLException {
        try (Connection conn = getConnection()) {
            action.accept(conn);
        }
    }

    protected <T> T executeQuery(SqlFunction<T> action) throws SQLException {
        try (Connection conn = getConnection()) {
            return action.apply(conn);
        }
    }

    protected void executeInTransaction(SqlConsumer action) throws SQLException {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                action.accept(conn);
                conn.commit();
            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    protected void setNullableString(PreparedStatement pstmt, int index, String value) throws SQLException {
        if (value != null && !value.trim().isEmpty() && !"-".equals(value.trim())) {
            pstmt.setString(index, value.trim());
        } else {
            pstmt.setNull(index, Types.VARCHAR);
        }
    }

    protected void setNullablePositiveInt(PreparedStatement pstmt, int index, int value) throws SQLException {
        if (value > 0) {
            pstmt.setInt(index, value);
        } else {
            pstmt.setNull(index, Types.INTEGER);
        }
    }
}