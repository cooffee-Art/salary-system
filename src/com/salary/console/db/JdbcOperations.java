package com.salary.console.db;

import com.salary.console.validation.ValidationException;
import java.sql.Connection;
import java.sql.SQLException;

/** 确保写操作提交/回滚、连接关闭，并将驱动异常转换成可翻译的错误。 */
public final class JdbcOperations {
    private final DatabaseManager database;
    public JdbcOperations(DatabaseManager database) { this.database = database; }

    @FunctionalInterface
    public interface Work<T> { T run(Connection connection) throws SQLException; }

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
            if (Boolean.getBoolean("salary.db.debug")) {
                exception.printStackTrace();
            }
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
