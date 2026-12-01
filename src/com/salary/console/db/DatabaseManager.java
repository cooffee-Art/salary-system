package com.salary.console.db;

import com.salary.console.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * JDBC 连接管理。
 *
 * 只负责取得连接和探测数据库是否可用；具体 SQL 放在各 DAO 里。
 */
public final class DatabaseManager {

    private static final String DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";

    private final DatabaseConfig config;

    public DatabaseManager(DatabaseConfig config) {
        this.config = config;
    }

    /** 调用方必须用 try-with-resources 关闭。 */
    public Connection getConnection() throws SQLException {
        loadDriver();
        return DriverManager.getConnection(config.url(), config.user(), config.password());
    }

    /**
     * 探测数据库是否可用；不可用时允许退回到内存演示账号。
     */
    public boolean isAvailable() {
        try (Connection ignored = getConnection()) {
            return true;
        } catch (SQLException | RuntimeException exception) {
            return false;
        }
    }

    public String unavailableReason() {
        try (Connection ignored = getConnection()) {
            return "";
        } catch (SQLException exception) {
            return exception.getMessage();
        } catch (RuntimeException exception) {
            return exception.getClass().getSimpleName() + ": " + exception.getMessage();
        }
    }

    private static void loadDriver() {
        try {
            Class.forName(DRIVER_CLASS);
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(
                    "MySQL Connector/J not found on classpath. "
                            + "Put lib/mysql-connector-j-8.4.0.jar under lib/ and add lib/* to -cp.",
                    exception);
        }
    }
}
