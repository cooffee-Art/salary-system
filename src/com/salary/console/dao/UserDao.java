package com.salary.console.dao;

import com.salary.console.db.DatabaseManager;
import com.salary.console.model.Role;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Optional;

/**
 * sys_user 表的 JDBC 访问。
 *
 * <p>全部使用 PreparedStatement，用户名作为参数传入，避免 SQL 注入。
 * 登录密码只以哈希形式读取，不在 DAO 中比较或输出明文。</p>
 */
public final class UserDao {

    private static final String SELECT_BY_USERNAME = """
            SELECT id, username, password_hash, role, status, emp_id
            FROM sys_user
            WHERE username = ?
            """;

    private final DatabaseManager database;

    public UserDao(DatabaseManager database) {
        this.database = database;
    }

    /** 按登录名查询用户；不存在时返回 Optional.empty()，由认证服务统一给失败提示。 */
    public Optional<UserRecord> findByUsername(String username) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_USERNAME)) {

            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        }
    }

    /** 把 ResultSet 当前行映射为 UserRecord；emp_id 为 NULL 时显式转为 null。 */
    private UserRecord mapRow(ResultSet resultSet) throws SQLException {
        int empId = resultSet.getInt("emp_id");
        Integer nullableEmpId = resultSet.wasNull() ? null : empId;
        return new UserRecord(
                resultSet.getInt("id"),
                resultSet.getString("username"),
                resultSet.getString("password_hash"),
                Role.valueOf(resultSet.getString("role").trim().toUpperCase()),
                resultSet.getInt("status"),
                nullableEmpId
        );
    }

    /** 测试/诊断使用：统计某个用户名行数，验证唯一键是否生效。 */
    public int countByUsername(String username) throws SQLException {
        String sql = "SELECT COUNT(*) FROM sys_user WHERE username = ?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    /** 预留的管理员建号方法；密码必须传入已哈希的值，禁止传明文。 */
    public void insert(String username, String passwordHash, Role role, Integer empId) throws SQLException {
        String sql = "INSERT INTO sys_user (username, password_hash, role, status, emp_id) VALUES (?, ?, ?, 1, ?)";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setString(2, passwordHash);
            statement.setString(3, role.name());
            if (empId == null) {
                statement.setNull(4, Types.INTEGER);
            } else {
                statement.setInt(4, empId);
            }
            statement.executeUpdate();
        }
    }
}
