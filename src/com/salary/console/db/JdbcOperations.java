package com.salary.console.db;

import com.salary.console.validation.ValidationException;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * JDBC 事务模板。
 *
 * <p>每次业务调用只创建一个连接，关闭自动提交；成功时 commit，异常时 rollback；
 * 最后把 SQLException 转换成带语言包 key 的 ValidationException，SQL 原始异常保留为 cause。</p>
 *
 * <p>用法：</p>
 * <pre>{@code
 * new JdbcOperations(database).transaction(connection -> {
 *     Employee employee = employeeDao.find(connection, id, false);
 *     return employee;
 * });
 * }</pre>
 */
public final class JdbcOperations {
    private final DatabaseManager database;

    /** 注入连接工厂；不直接保存 Connection，避免长连接和线程安全问题。 */
    public JdbcOperations(DatabaseManager database) { this.database = database; }

    /** 事务中的回调：拿到 Connection 后执行 SQL，可抛出 SQLException。 */
    @FunctionalInterface
    public interface Work<T> { T run(Connection connection) throws SQLException; }

    /**
     * 在单个事务中执行回调。
     *
     * @param work 业务 SQL 回调；返回业务对象
     * @return 回调结果
     */
    public <T> T transaction(Work<T> work) {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                try { connection.rollback(); } catch (SQLException rollback) { exception.addSuppressed(rollback); }
                throw exception;
            }
        } catch (SQLException exception) {
            // 只有显式打开 -Dsalary.db.debug=true 时打印底层堆栈，避免正常业务错误刷屏。
            if (Boolean.getBoolean("salary.db.debug")) {
                exception.printStackTrace();
            }
            // MySQL 错误码映射：唯一冲突、外键约束、表/字段缺失分别给可翻译的 key。
            String key = switch (exception.getErrorCode()) {
                case 1062 -> "validation.recordDuplicate";
                case 1451 -> "department.inUse";
                case 1452 -> "department.notFound";
                case 1054, 1146 -> "db.schemaError";
                default -> "db.connectionError";
            };
            ValidationException error = new ValidationException(key);
            error.initCause(exception);
            throw error;
        }
    }
}
