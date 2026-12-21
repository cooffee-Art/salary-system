package com.salary.console.dao;

import com.salary.console.model.Department;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * sys_department 表的 JDBC 访问。
 *
 * <p>只提供基础 CRUD 和引用检查；业务权限、事务和错误翻译由
 * {@code DepartmentService} / {@code JdbcOperations} 负责。</p>
 */
public final class DepartmentDao {
    /** 按 ID 查询部门列表，供控制台下拉式展示使用。 */
    public List<Department> list(Connection connection) throws SQLException {
        List<Department> result = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT id,dept_name FROM sys_department ORDER BY id");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) result.add(new Department(rows.getInt(1), rows.getString(2)));
        }
        return result;
    }

    /** 判断部门 ID 是否存在，用于员工新增/修改前的外键预检查。 */
    public boolean exists(Connection connection, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM sys_department WHERE id=?")) {
            statement.setInt(1, id);
            try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        }
    }

    /** 判断部门名是否已存在；excludedId 用于修改时排除当前记录。 */
    public boolean duplicate(Connection connection, String name, int excludedId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM sys_department WHERE dept_name=? AND id<>?")) {
            statement.setString(1, name); statement.setInt(2, excludedId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        }
    }

    /** 新增部门并返回自增 ID；返回 keys 为空时抛出 SQLException。 */
    public int insert(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO sys_department(dept_name) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name); statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
                throw new SQLException("Generated department ID missing");
            }
        }
    }

    /** 按 ID 修改部门名；返回 false 表示没有匹配行。 */
    public boolean update(Connection connection, int id, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("UPDATE sys_department SET dept_name=? WHERE id=?")) {
            statement.setString(1, name); statement.setInt(2, id); return statement.executeUpdate() > 0;
        }
    }

    /** 按 ID 删除部门；如果有员工外键引用，数据库会抛出 1451 由外层翻译。 */
    public boolean delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM sys_department WHERE id=?")) {
            statement.setInt(1, id); return statement.executeUpdate() > 0;
        }
    }
}
