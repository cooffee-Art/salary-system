package com.salary.console.db;

import com.salary.console.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * JDBC 连接管理。
 *
 * <p>只负责三件事：加载 MySQL 驱动、按配置取得连接、探测数据库是否可用。
 * 具体 SQL 全部在 DAO 中；本类不缓存连接，调用方用 try-with-resources 关闭。</p>
 */
public final class DatabaseManager {

    /** MySQL Connector/J 8.x/9.x 的驱动类名。 */
    private static final String DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";

    /** 由 DatabaseConfig 提供的不可变连接配置。 */
    private final DatabaseConfig config;

    public DatabaseManager(DatabaseConfig config) {
        this.config = config;
    }

    /**
     * 获取一条新的 JDBC 连接。
     *
     * @return 已打开的 Connection，调用方必须使用 try-with-resources 关闭
     * @throws SQLException 数据库服务未启动、密码错误、库不存在等
     */
    public Connection getConnection() throws SQLException {
        loadDriver();
        return DriverManager.getConnection(config.url(), config.user(), config.password());
    }

    /**
     * 探测数据库是否可用；不可用时允许退回到内存演示账号。
     *
     * <p>只在启动阶段用于决定认证/薪资服务是否启用 JDBC，不会向用户抛出异常。</p>
     */
    public boolean isAvailable() {
        try (Connection ignored = getConnection()) {
            return true;
        } catch (SQLException | RuntimeException exception) {
            return false;
        }
    }

    /** 返回数据库不可用的可读原因；连接成功时返回空字符串，供启动诊断使用。 */
    public String unavailableReason() {
        try (Connection ignored = getConnection()) {
            return "";
        } catch (SQLException exception) {
            return exception.getMessage();
        } catch (RuntimeException exception) {
            return exception.getClass().getSimpleName() + ": " + exception.getMessage();
        }
    }

    /** 显式加载驱动，兼容只把 Connector/J 放在 classpath 而不注册驱动的运行方式。 */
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
