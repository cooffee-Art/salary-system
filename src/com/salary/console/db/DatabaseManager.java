package com.salary.console.db;

import com.salary.console.config.DatabaseConfig;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** 每个业务操作取得独立连接；调用方通过 try-with-resources 关闭。 */
public final class DatabaseManager {
    private final DatabaseConfig config;

    public DatabaseManager(DatabaseConfig config) { this.config = config; }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(config.url(), config.user(), config.password());
    }
}
