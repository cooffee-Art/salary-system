package com.salary.console;

import com.salary.console.config.DatabaseConfig;
import com.salary.console.dao.EmployeeDao;
import com.salary.console.db.DatabaseManager;
import com.salary.console.db.JdbcOperations;
import com.salary.console.model.*;
import com.salary.console.service.EmployeeService;
import com.salary.console.service.DepartmentService;
import java.sql.*;
import java.time.LocalDate;
import static com.salary.console.TestSupport.*;

/**
 * 员工/部门 JDBC 集成测试（无测试框架，main 直接跑）。
 *
 * <p>只能在名称以 {@code salary_console_test_} 开头的专用库运行；
 * 会清空业务表并写入测试员工，结束后清理。覆盖 CRUD、分页/搜索、唯一约束、
 * 部门外键、权限拒绝和删除/离职分支。</p>
 */
public final class EmployeeJdbcTestMain {
    private static final Session ADMIN = new Session("admin", Role.ADMIN, null);
    private static final Session USER = new Session("employee", Role.EMPLOYEE, 2);
    private static int sequence;

    /** 生成一条测试员工；seq 保证工号/邮箱/手机号在测试进程内唯一。 */
    private static Employee employee(int department) {
        int number = ++sequence;
        return new Employee(0, String.format("E%03d", 100 + number), "Tester", "M",
                "test" + number + "@example.com",
                String.format("138%08d", number), department, LocalDate.of(2024, 1, 1), null, 1, null);
    }

    /** 保持其它字段不变，只替换需要测试的唯一字段和部门。 */
    private static Employee change(Employee e, String empNo, String email, String phone, int department) {
        return new Employee(0, empNo, e.name(), e.gender(), email, phone, department, e.hireDate(), e.leaveDate(), e.status(), null);
    }

    /** 主测试流程：先确认测试库名称，再清空业务数据并逐节执行断言。 */
    public static void main(String[] args) throws Exception {
        DatabaseManager database = new DatabaseManager(DatabaseConfig.load());
        try (Connection connection = database.getConnection()) {
            if (!connection.getCatalog().startsWith("salary_console_test_"))
                throw new IllegalStateException("Use a dedicated salary_console_test_* database");
        }

        // 集成测试要求从空业务数据开始，不能依赖 init.sql 的演示数据。
        try (Connection connection = database.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DELETE FROM sys_salary");
            statement.execute("DELETE FROM sys_user");
            statement.execute("DELETE FROM sys_employee");
            statement.execute("DELETE FROM sys_department");
        }

        EmployeeService employees = new EmployeeService(database);
        DepartmentService departments = new DepartmentService(database);
        int development = departments.create(ADMIN, " Development ");
        int finance = departments.create(ADMIN, "Finance");
        check(departments.list(ADMIN).size() == 2, "department create/list");
        fails("department.duplicate", () -> departments.create(ADMIN, "Development"));
        fails("department.duplicate", () -> departments.create(ADMIN, "development"));
        fails("validation.fieldRequired", () -> departments.create(ADMIN, " "));
        fails("department.notFound", () -> departments.update(ADMIN, Integer.MAX_VALUE, "Missing"));
        departments.update(ADMIN, finance, "Finance Updated");
        check(departments.list(ADMIN).get(1).deptName().equals("Finance Updated"), "rename department");
        fails("department.duplicate", () -> departments.update(ADMIN, finance, "Development"));

        Employee first = employees.create(ADMIN, employee(development));
        check(first.id() > 0 && first.deptName().equals("Development"), "generated ID and join");
        check(employees.existsByEmpNo(ADMIN, first.empNo()), "existsByEmpNo finds existing empNo");
        check(!employees.existsByEmpNo(ADMIN, "E999"), "existsByEmpNo ignores missing empNo");
        fails("employee.empNo.duplicate", () -> {
            try (Connection connection = database.getConnection()) {
                new EmployeeDao().insert(connection, first);
            } catch (SQLException exception) {
                throw new RuntimeException(exception);
            }
        });
        check(employees.find(ADMIN, first.id()).email().equals(first.email()), "read persistence");
        Employee other = employee(finance);
        fails("employee.duplicate", () -> employees.create(ADMIN, change(other, first.empNo(), other.email(), other.phone(), finance)));
        fails("employee.duplicate", () -> employees.create(ADMIN, change(other, other.empNo(), first.email(), other.phone(), finance)));
        fails("employee.duplicate", () -> employees.create(ADMIN, change(other, other.empNo(), other.email(), first.phone(), finance)));
        fails("department.notFound", () -> employees.create(ADMIN, change(other, other.empNo(), other.email(), other.phone(), Integer.MAX_VALUE)));
        fails("validation.fieldRequired", () -> employees.create(ADMIN, change(other, "", other.email(), other.phone(), finance)));
        fails("validation.email", () -> employees.create(ADMIN, change(other, other.empNo(), "bad-email", other.phone(), finance)));
        fails("validation.phone", () -> employees.create(ADMIN, change(other, other.empNo(), other.email(), "123", finance)));
        fails("validation.fieldRequired", () -> employees.create(ADMIN, change(other, other.empNo(), other.email(), other.phone(), 0)));
        check(employees.search(ADMIN, "", null, 1, 10).total() == 1, "failed writes rolled back");

        Employee second = employees.create(ADMIN, other);
        employees.update(ADMIN, first.id(), first);
        check(employees.find(ADMIN, first.id()).empNo().equals(first.empNo()), "keep own unique values");
        fails("employee.duplicate", () -> employees.update(ADMIN, second.id(), first));
        check(employees.find(ADMIN, second.id()).empNo().equals(second.empNo()), "failed update unchanged");
        Employee cleared = new Employee(0, first.empNo(), "Edited", null, first.email(), first.phone(), finance, null, null, 0, null);
        employees.update(ADMIN, first.id(), cleared);
        Employee updated = employees.find(ADMIN, first.id());
        check(updated.gender() == null && updated.hireDate() == null && updated.status() == 0, "clear optional fields");
        check(updated.deptId() == finance && updated.deptName().equals("Finance Updated"), "department transfer");
        fails("employee.notFound", () -> employees.find(ADMIN, Integer.MAX_VALUE));
        fails("employee.notFound", () -> employees.update(ADMIN, Integer.MAX_VALUE, employee(finance)));
        fails("employee.notFound", () -> employees.delete(ADMIN, Integer.MAX_VALUE));
        fails("validation.id", () -> employees.find(ADMIN, 0));
        fails("department.inUse", () -> departments.delete(ADMIN, finance));

        for (int index = 0; index < 12; index++) employees.create(ADMIN, employee(development));
        EmployeePage page = employees.search(ADMIN, "", null, 0, 1000);
        check(page.page() == 1 && page.size() == 100 && page.total() == 14, "pagination bounds");
        check(employees.search(ADMIN, "", null, 2, 10).records().size() == 4, "page two");
        check(employees.search(ADMIN, "", null, 99, 10).records().isEmpty(), "out of range");
        check(employees.search(ADMIN, "Development", development, 1, 10).total() == 12, "department keyword and ID");
        check(employees.search(ADMIN, second.empNo(), development, 1, 10).total() == 0, "OR conditions grouped");
        check(employees.search(ADMIN, "' OR 1=1 --", null, 1, 10).total() == 0, "SQL injection is data");
        int special = departments.create(ADMIN, "O'Brien");
        check(departments.list(ADMIN).stream().anyMatch(d -> d.id() == special), "parameterized department name");
        departments.delete(ADMIN, special);

        // 工号格式：必须 E + 3 位数字；小写自动转大写；姓名不允许数字
        fails("validation.empNo.format", () -> employees.create(ADMIN,
                change(employee(finance), "E01", "bad-empno@example.com", "13900000101", finance)));
        Employee normalized = employees.create(ADMIN,
                change(employee(finance), "e001", "lower-empno@example.com", "13900000102", finance));
        check("E001".equals(normalized.empNo()), "lowercase empNo normalized to uppercase");
        Employee badName = new Employee(0, "E998", "张三1", "M", "bad-name@example.com",
                "13900000103", finance, LocalDate.of(2024, 1, 1), null, 1, null);
        fails("validation.name.format", () -> employees.create(ADMIN, badName));

        fails("validation.forbidden", () -> employees.create(USER, employee(development)));
        fails("validation.forbidden", () -> employees.search(USER, "", null, 1, 10));
        fails("validation.forbidden", () -> employees.update(USER, first.id(), first));
        fails("validation.forbidden", () -> employees.delete(USER, first.id()));
        fails("validation.forbidden", () -> departments.list(USER));
        fails("validation.forbidden", () -> departments.create(null, "Forbidden"));

        check(!employees.delete(ADMIN, second.id()), "delete without salary");
        fails("employee.notFound", () -> employees.find(ADMIN, second.id()));
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO sys_salary(emp_id,salary_month,base_pay,actual_pay) VALUES (?, '2024-01',100,100)")) {
            statement.setInt(1, first.id()); statement.executeUpdate();
        }
        check(employees.delete(ADMIN, first.id()), "retire with salary");
        check(employees.find(ADMIN, first.id()).status() == 0, "retired persisted");
        check(employees.delete(ADMIN, first.id()), "repeated retirement");
        try (Connection connection = database.getConnection(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM sys_salary")) {
            result.next(); check(result.getInt(1) == 1, "salary retained");
        }
        // 直接触发唯一约束，验证并发预检查失效时的数据库兜底和回滚。
        fails("validation.recordDuplicate", () -> new JdbcOperations(database).transaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("UPDATE sys_employee SET email=? WHERE emp_no<>?")) {
                statement.setString(1, first.email()); statement.setString(2, first.empNo()); statement.executeUpdate();
            }
            return null;
        }));
        try (Connection connection = database.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE sys_salary");
        }
        Employee unknown = employees.create(ADMIN, employee(development));
        check(employees.delete(ADMIN, unknown.id()), "missing salary module retires conservatively");
        check(employees.find(ADMIN, unknown.id()).status() == 0, "unknown history preserved");
        report("Employee/department JDBC");
    }
}
