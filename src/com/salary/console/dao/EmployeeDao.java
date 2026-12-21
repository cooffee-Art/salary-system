package com.salary.console.dao;

import com.salary.console.model.Employee;
import com.salary.console.model.EmployeePage;
import com.salary.console.validation.ValidationException;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * sys_employee 表的 JDBC 访问层。
 *
 * <p>所有用户输入都通过 PreparedStatement 绑定；连接及事务归 Service 管理。
 * 本类负责结果映射、分页查询和唯一约束异常翻译，不负责权限判断。</p>
 */
public final class EmployeeDao {
    private static final String SELECT = "SELECT e.*, d.dept_name FROM sys_employee e "
            + "LEFT JOIN sys_department d ON e.dept_id=d.id ";

    /** 按 ID 查询单条员工；lock=true 时使用 SELECT ... FOR UPDATE 做行锁。 */
    public Employee find(Connection connection, int id, boolean lock) throws SQLException {
        // 行锁直接作用于员工表，避免同时锁定连表中的部门记录。
        String sql = lock ? "SELECT e.*, NULL AS dept_name FROM sys_employee e WHERE e.id=? FOR UPDATE"
                : SELECT + "WHERE e.id=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) { return result.next() ? map(result) : null; }
        }
    }

    /** 按姓名/工号/部门关键字和部门 ID 分页查询；先查总数，再查当前页。 */
    public EmployeePage search(Connection connection, String keyword, Integer deptId,
                               int page, int size) throws SQLException {
        String where = "WHERE (?='' OR e.name LIKE ? OR e.emp_no LIKE ? OR d.dept_name LIKE ?)"
                + " AND (? IS NULL OR e.dept_id=?)";
        long total;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM sys_employee e LEFT JOIN sys_department d ON e.dept_id=d.id " + where)) {
            bindSearch(statement, keyword, deptId);
            try (ResultSet result = statement.executeQuery()) { result.next(); total = result.getLong(1); }
        }
        List<Employee> employees = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT + where + " ORDER BY e.id LIMIT ? OFFSET ?")) {
            bindSearch(statement, keyword, deptId);
            statement.setInt(7, size);
            statement.setLong(8, ((long) page - 1) * size);
            try (ResultSet result = statement.executeQuery()) { while (result.next()) employees.add(map(result)); }
        }
        return new EmployeePage(employees, total, page, size);
    }

    /** 为分页查询绑定 6 个位置参数，避免重复写参数绑定代码。 */
    private void bindSearch(PreparedStatement statement, String keyword, Integer deptId) throws SQLException {
        statement.setString(1, keyword);
        for (int index = 2; index <= 4; index++) statement.setString(index, "%" + keyword + "%");
        statement.setObject(5, deptId, Types.INTEGER);
        statement.setObject(6, deptId, Types.INTEGER);
    }

    /** 综合检查 emp_no、email、phone 是否与其它员工重复；修改时排除 excludedId。 */
    public boolean duplicate(Connection connection, Employee employee, int excludedId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM sys_employee "
                + "WHERE id<>? AND (emp_no=? OR email=? OR phone=?)")) {
            statement.setInt(1, excludedId);
            statement.setString(2, employee.empNo());
            statement.setString(3, employee.email());
            statement.setString(4, employee.phone());
            try (ResultSet result = statement.executeQuery()) { result.next(); return result.getLong(1) > 0; }
        }
    }

    /** 新增/修改前快速检查工号是否已存在；excludedId=当前员工用于修改时排除自己。 */
    /** 新增/修改前快速检查工号是否已存在；excludedId 用于修改时排除当前员工。 */
    public boolean existsByEmpNo(Connection connection, String empNo, int excludedId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(1) FROM sys_employee WHERE emp_no=? AND id<>?")) {
            statement.setString(1, empNo);
            statement.setInt(2, excludedId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getLong(1) > 0;
            }
        }
    }

    /** 新增场景的简化查重，等价于 excludedId=0。 */
    public boolean existsByEmpNo(Connection connection, String empNo) throws SQLException {
        return existsByEmpNo(connection, empNo, 0);
    }

    /**
     * 插入员工并返回自增 ID。
     *
     * <p>MySQL 1062 如果是 uk_emp_no 冲突，转换为 employee.empNo.duplicate；
     * 其它唯一键冲突保留为 SQLException，交给 JdbcOperations 统一映射。</p>
     */
    public int insert(Connection connection, Employee employee) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO sys_employee "
                + "(emp_no,name,gender,email,phone,dept_id,hire_date,leave_date,status) VALUES (?,?,?,?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            bindEmployee(statement, employee);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
                throw new SQLException("Generated employee ID missing");
            }
        } catch (SQLIntegrityConstraintViolationException exception) {
            if (Boolean.getBoolean("salary.db.debug")) {
                exception.printStackTrace();
            }
            String message = exception.getMessage() == null
                    ? "" : exception.getMessage().toLowerCase(Locale.ROOT);
            if (exception.getErrorCode() == 1062 && message.contains("uk_emp_no")) {
                ValidationException error = new ValidationException("employee.empNo.duplicate");
                error.initCause(exception);
                throw error;
            }
            throw exception;
        }
    }

    /** 按 ID 更新员工全部可编辑字段；返回 void，调用方通过事务最终查询确认结果。 */
    public void update(Connection connection, int id, Employee employee) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("UPDATE sys_employee SET "
                + "emp_no=?,name=?,gender=?,email=?,phone=?,dept_id=?,hire_date=?,leave_date=?,status=? WHERE id=?")) {
            bindEmployee(statement, employee);
            statement.setInt(10, id);
            statement.executeUpdate();
        }
    }

    /** 将 Employee 字段按 INSERT/UPDATE 的占位顺序绑定到 PreparedStatement。 */
    private void bindEmployee(PreparedStatement statement, Employee employee) throws SQLException {
        statement.setString(1, employee.empNo()); statement.setString(2, employee.name());
        statement.setString(3, employee.gender()); statement.setString(4, employee.email());
        statement.setString(5, employee.phone()); statement.setInt(6, employee.deptId());
        statement.setObject(7, employee.hireDate(), Types.DATE);
        statement.setObject(8, employee.leaveDate(), Types.DATE);
        statement.setInt(9, employee.status());
    }

    /** 薪资模块尚未建表时，也保守地转离职，禁止丢失潜在的历史关联。 */
    public boolean hasSalaryOrUnknown(Connection connection, int id) throws SQLException {
        try (ResultSet tables = connection.getMetaData().getTables(
                connection.getCatalog(), null, "sys_salary", new String[]{"TABLE"})) {
            if (!tables.next()) return true;
        }
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM sys_salary WHERE emp_id=? LIMIT 1")) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) { return result.next(); }
        }
    }

    /** 删除或转为离职；retire=true 只更新 status=0，false 才执行物理删除。 */
    public void deleteOrRetire(Connection connection, int id, boolean retire) throws SQLException {
        String sql = retire ? "UPDATE sys_employee SET status=0 WHERE id=?" : "DELETE FROM sys_employee WHERE id=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id); statement.executeUpdate();
        }
    }

    /** 通用结果集映射：把数据库列转换成不可变 Employee record。 */
    private Employee map(ResultSet result) throws SQLException {
        Date hireDate = result.getDate("hire_date");
        Date leaveDate = result.getDate("leave_date");
        return new Employee(result.getInt("id"), result.getString("emp_no"), result.getString("name"),
                result.getString("gender"), result.getString("email"), result.getString("phone"),
                result.getInt("dept_id"),
                hireDate == null ? null : hireDate.toLocalDate(),
                leaveDate == null ? null : leaveDate.toLocalDate(),
                result.getInt("status"), result.getString("dept_name"));
    }
}
