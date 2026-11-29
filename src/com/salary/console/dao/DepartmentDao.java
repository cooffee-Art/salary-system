package com.salary.console.dao;

import com.salary.console.model.Department;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class DepartmentDao {
    public List<Department> list(Connection connection) throws SQLException {
        List<Department> result = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT id,dept_name FROM sys_department ORDER BY id");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) result.add(new Department(rows.getInt(1), rows.getString(2)));
        }
        return result;
    }

    public boolean exists(Connection connection, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM sys_department WHERE id=?")) {
            statement.setInt(1, id);
            try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        }
    }

    public boolean duplicate(Connection connection, String name, int excludedId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM sys_department WHERE dept_name=? AND id<>?")) {
            statement.setString(1, name); statement.setInt(2, excludedId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        }
    }

    public int insert(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO sys_department(dept_name) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name); statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
                throw new SQLException("Generated department ID missing");
            }
        }
    }

    public boolean update(Connection connection, int id, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("UPDATE sys_department SET dept_name=? WHERE id=?")) {
            statement.setString(1, name); statement.setInt(2, id); return statement.executeUpdate() > 0;
        }
    }

    public boolean delete(Connection connection, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM sys_department WHERE id=?")) {
            statement.setInt(1, id); return statement.executeUpdate() > 0;
        }
    }
}
