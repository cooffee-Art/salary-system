package com.salary.console.dao;

import com.salary.console.db.DatabaseManager;
import com.salary.console.db.JdbcOperations;
import com.salary.console.salary.model.SalaryRecord;
import com.salary.console.validation.ValidationException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 薪资记录 DAO（原生 JDBC）。
 *
 * <p>与 {@link EmployeeDao} 保持一致：核心方法接收 {@link Connection}，
 * 事务由调用方（Service / {@link JdbcOperations}）管理；
 * 同时提供无 Connection 参数的便捷方法，内部从 {@link DatabaseManager} 取连接，
 * 方便脚本或测试直接调用。</p>
 *
 * <p>字段映射：</p>
 * <ul>
 *   <li>{@code SalaryRecord.id}          ↔ {@code sys_salary.id}</li>
 *   <li>{@code SalaryRecord.employeeId}  ↔ {@code sys_salary.emp_id}</li>
 *   <li>{@code SalaryRecord.salaryMonth} ↔ {@code sys_salary.salary_month}</li>
 *   <li>{@code SalaryRecord.empId}       ↔ {@code sys_employee.emp_no}（工号，仅用于展示）</li>
 * </ul>
 *
 * <p>表上有联合唯一约束 {@code uk_emp_month(emp_id, salary_month)}，
 * 重复插入会抛出 {@link ValidationException}（key: {@code salary.duplicate}），
 * 由上层统一翻译成"该员工本月薪资已存在"。</p>
 */
public final class SalaryDao {

    private static final String SELECT = "SELECT s.id, s.emp_id, s.salary_month, "
            + "s.base_pay, s.bonus, s.deduction, s.actual_pay, "
            + "e.emp_no, e.name AS emp_name "
            + "FROM sys_salary s "
            + "LEFT JOIN sys_employee e ON e.id = s.emp_id ";

    private static final String INSERT = "INSERT INTO sys_salary "
            + "(emp_id, salary_month, base_pay, bonus, deduction, actual_pay) "
            + "VALUES (?, ?, ?, ?, ?, ?)";

    /** MySQL 唯一键冲突错误码 */
    private static final int MYSQL_DUPLICATE_KEY = 1062;

    /** 可选的连接管理器：仅无 Connection 参数的便捷方法需要 */
    private final DatabaseManager database;
    private final JdbcOperations jdbc;

    /** 供 Service 以"传 Connection"方式使用。 */
    public SalaryDao() {
        this.database = null;
        this.jdbc = null;
    }

    /** 供便捷方法使用：内部自行获取连接。 */
    public SalaryDao(DatabaseManager database) {
        this.database = database;
        this.jdbc = database == null ? null : new JdbcOperations(database);
    }

    // ------------------------------------------------------------------
    // 写操作
    // ------------------------------------------------------------------

    /**
     * 插入一条薪资记录（调用方管理连接与事务）。
     *
     * @throws ValidationException 当月该员工已存在薪资记录时
     */
    public void insert(Connection connection, SalaryRecord record) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, record.getEmployeeId());
            statement.setString(2, record.getSalaryMonth());
            statement.setBigDecimal(3, record.getBaseSalary());
            statement.setBigDecimal(4, zeroIfNull(record.getBonus()));
            statement.setBigDecimal(5, zeroIfNull(record.getDeduction()));
            statement.setBigDecimal(6, record.getActualSalary());
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    record.setId(keys.getInt(1));
                }
            }
        } catch (SQLIntegrityConstraintViolationException exception) {
            if (exception.getErrorCode() == 1452) {
                throw foreignKeyException(exception);
            }
            throw duplicateException(exception);
        } catch (SQLException exception) {
            // 个别驱动/版本不抛 SQLIntegrityConstraintViolationException，只给错误码 1062
            if (exception.getErrorCode() == 1452) {
                throw foreignKeyException(exception);
            }
            if (exception.getErrorCode() == MYSQL_DUPLICATE_KEY
                    || "23000".equals(exception.getSQLState())) {
                throw duplicateException(exception);
            }
            throw exception;
        }
    }

    /** 便捷方法：自行获取连接并在事务中插入。 */
    public void insert(SalaryRecord record) {
        requireDatabase();
        jdbc.transaction(connection -> {
            insert(connection, record);
            return null;
        });
    }

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    /** 按员工 ID + 月份查询单条记录；不存在返回 null。 */
    public SalaryRecord findByEmpIdAndMonth(Connection connection, int empId, String month)
            throws SQLException {
        String sql = SELECT + "WHERE s.emp_id = ? AND s.salary_month = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, empId);
            statement.setString(2, month);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? map(result) : null;
            }
        }
    }

    /** 便捷方法：自行获取连接查询单条记录。 */
    public SalaryRecord findByEmpIdAndMonth(int empId, String month) {
        requireDatabase();
        return jdbc.transaction(connection -> findByEmpIdAndMonth(connection, empId, month));
    }

    /** 查询某月全部薪资记录（按员工 ID 升序）；无数据返回空列表。 */
    public List<SalaryRecord> findByMonth(Connection connection, String month) throws SQLException {
        String sql = SELECT + "WHERE s.salary_month = ? ORDER BY s.emp_id";
        List<SalaryRecord> records = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, month);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    records.add(map(result));
                }
            }
        }
        return records;
    }

    /** 便捷方法：自行获取连接查询某月记录。 */
    public List<SalaryRecord> findByMonth(String month) {
        requireDatabase();
        return jdbc.transaction(connection -> findByMonth(connection, month));
    }

    /** 查询某员工的全部历史薪资，按月份升序；无数据返回空列表。 */
    public List<SalaryRecord> findByEmployee(Connection connection, int empId) throws SQLException {
        String sql = SELECT + "WHERE s.emp_id = ? ORDER BY s.salary_month ASC";
        List<SalaryRecord> records = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, empId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    records.add(map(result));
                }
            }
        }
        return records;
    }

    /** 便捷方法：自行获取连接查询员工历史。 */
    public List<SalaryRecord> findByEmployee(int empId) {
        requireDatabase();
        return jdbc.transaction(connection -> findByEmployee(connection, empId));
    }

    /**
     * 更新某员工某月薪资；记录不存在返回 {@code false}。
     * 调用方应先用 {@link SalaryCalculator} 算好 {@code actualSalary} 再写入。
     */
    public boolean update(Connection connection, int empId, String month, SalaryRecord record) throws SQLException {
        String sql = "UPDATE sys_salary SET base_pay=?, bonus=?, deduction=?, actual_pay=? "
                + "WHERE emp_id=? AND salary_month=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, record.getBaseSalary());
            statement.setBigDecimal(2, zeroIfNull(record.getBonus()));
            statement.setBigDecimal(3, zeroIfNull(record.getDeduction()));
            statement.setBigDecimal(4, record.getActualSalary());
            statement.setInt(5, empId);
            statement.setString(6, month);
            return statement.executeUpdate() > 0;
        }
    }

    /** 便捷方法：自行获取连接并在事务中更新。 */
    public boolean update(int empId, String month, SalaryRecord record) {
        requireDatabase();
        return jdbc.transaction(connection -> update(connection, empId, month, record));
    }

    /** 删除某员工某月薪资；记录不存在返回 {@code false}。 */
    public boolean delete(Connection connection, int empId, String month) throws SQLException {
        String sql = "DELETE FROM sys_salary WHERE emp_id=? AND salary_month=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, empId);
            statement.setString(2, month);
            return statement.executeUpdate() > 0;
        }
    }

    /** 便捷方法：自行获取连接并在事务中删除。 */
    public boolean delete(int empId, String month) {
        requireDatabase();
        return jdbc.transaction(connection -> delete(connection, empId, month));
    }

    // ------------------------------------------------------------------
    // 部门月度报表
    // ------------------------------------------------------------------

    /**
     * 部门月度薪资汇总（按部门 + 月份聚合）。
     *
     * <p>返回每行：{@code dept_name, emp_count, total_base, total_bonus,
     * total_deduction, total_actual}，金额为 {@link BigDecimal}，人数为 {@link Long}。</p>
     *
     * <p>SQL 与 README 的报表口径一致：只统计 {@code sys_salary} 中该月记录，
     * 通过员工关联部门；部门下当月无薪资记录则不会出现。</p>
     */
    public List<Map<String, Object>> getDepartmentMonthlyReport(Connection connection, String month)
            throws SQLException {
        String sql = "SELECT d.dept_name, "
                + "COUNT(DISTINCT e.id) AS emp_count, "
                + "COALESCE(SUM(s.base_pay), 0) AS total_base, "
                + "COALESCE(SUM(s.bonus), 0) AS total_bonus, "
                + "COALESCE(SUM(s.deduction), 0) AS total_deduction, "
                + "COALESCE(SUM(s.actual_pay), 0) AS total_actual "
                + "FROM sys_salary s "
                + "JOIN sys_employee e ON e.id = s.emp_id "
                + "JOIN sys_department d ON d.id = e.dept_id "
                + "WHERE s.salary_month = ? "
                + "GROUP BY d.id, d.dept_name "
                + "ORDER BY d.id";
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, month);
            try (ResultSet result = statement.executeQuery()) {
                ResultSetMetaData meta = result.getMetaData();
                int columns = meta.getColumnCount();
                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int index = 1; index <= columns; index++) {
                        row.put(meta.getColumnLabel(index), result.getObject(index));
                    }
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    /** 便捷方法：自行获取连接查询部门月度报表。 */
    public List<Map<String, Object>> getDepartmentMonthlyReport(String month) {
        requireDatabase();
        return jdbc.transaction(connection -> getDepartmentMonthlyReport(connection, month));
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /** 将联表查询结果映射为 SalaryRecord；emp_id 是数据库主键，empId 是展示用工号。 */
    private SalaryRecord map(ResultSet result) throws SQLException {
        SalaryRecord record = new SalaryRecord();
        record.setId(result.getInt("id"));
        record.setEmployeeId(result.getInt("emp_id"));
        record.setSalaryMonth(result.getString("salary_month"));
        record.setEmpId(result.getString("emp_no"));
        record.setEmpName(result.getString("emp_name"));
        record.setBaseSalary(result.getBigDecimal("base_pay"));
        record.setBonus(result.getBigDecimal("bonus"));
        record.setDeduction(result.getBigDecimal("deduction"));
        record.setActualSalary(result.getBigDecimal("actual_pay"));
        return record;
    }

    /** 将 uk_emp_month 冲突转为 salary.duplicate，并保留原始 SQLException 作为 cause。 */
    private ValidationException duplicateException(SQLException cause) {
        ValidationException error = new ValidationException("salary.duplicate");
        error.initCause(cause);
        return error;
    }

    /** 将员工外键失败转为 salary.employeeNotFound。 */
    private ValidationException foreignKeyException(SQLException cause) {
        ValidationException error = new ValidationException("salary.employeeNotFound");
        error.initCause(cause);
        return error;
    }

    /** JDBC 读出 null 金额时按 0 写入，确保数据库非空列约束不因空值失败。 */
    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 防止误用无 Connection 的便捷方法：没有 DatabaseManager 时给出可操作的错误。 */
    private void requireDatabase() {
        if (database == null || jdbc == null) {
            throw new IllegalStateException(
                    "SalaryDao 未配置 DatabaseManager：请使用接收 Connection 参数的方法，"
                            + "或通过 new SalaryDao(databaseManager) 构造。");
        }
    }
}
