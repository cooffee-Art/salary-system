package com.salary.console.service;

import com.salary.console.dao.EmployeeDao;
import com.salary.console.dao.SalaryDao;
import com.salary.console.db.DatabaseManager;
import com.salary.console.db.JdbcOperations;
import com.salary.console.model.Employee;
import com.salary.console.model.Session;
import com.salary.console.salary.model.SalaryRecord;
import com.salary.console.salary.service.SalaryCalculator;
import com.salary.console.validation.ValidationException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 薪资记录业务层（JDBC 增删改查）。
 *
 * <p>权限口径：管理员可按员工录入、查询、修改、删除薪资；普通员工只能读取本人历史，
 * 员工 ID 取自登录会话 {@link Session#empId()}，不接受外部传入。</p>
 *
 * <p>实发工资一律由 {@link SalaryCalculator} 计算后写入，金额使用 {@link BigDecimal}。</p>
 */
public final class SalaryService {

    private static final Pattern MONTH_PATTERN = Pattern.compile("\\d{4}-(0[1-9]|1[0-2])");

    private final JdbcOperations jdbc;
    private final SalaryDao salaries = new SalaryDao();
    private final EmployeeDao employees = new EmployeeDao();
    private final SalaryCalculator calculator = new SalaryCalculator();

    public SalaryService(DatabaseManager database) {
        jdbc = new JdbcOperations(database);
    }

    /** 管理员：查询指定员工的全部月度历史，按月份升序。 */
    public List<SalaryRecord> history(Session session, int empId) {
        EmployeeService.requireAdmin(session);
        return jdbc.transaction(connection -> {
            requireEmployee(connection, empId);
            return salaries.findByEmployee(connection, empId);
        });
    }

    /** 普通员工：查询本人全部月度历史。 */
    public List<SalaryRecord> myHistory(Session session) {
        requireOwnSalary(session);
        return jdbc.transaction(connection -> salaries.findByEmployee(connection, session.empId()));
    }

    /** 普通员工：查询本人某月薪资；不存在抛 {@code salary.notFound}。 */
    public SalaryRecord myFind(Session session, String month) {
        requireOwnSalary(session);
        validateMonth(month);
        return jdbc.transaction(connection -> {
            SalaryRecord record = salaries.findByEmpIdAndMonth(connection, session.empId(), month);
            if (record == null) throw new ValidationException("salary.notFound");
            return record;
        });
    }

    /** 兼容“我的薪资”服务接口：只按当前会话绑定员工查询本人某月薪资。 */
    public SalaryRecord findOwnSalary(Session session, String month) {
        return myFind(session, month);
    }

    /** 管理员：按员工 + 月份查询单条记录；不存在抛 {@code salary.notFound}。 */
    public SalaryRecord find(Session session, int empId, String month) {
        EmployeeService.requireAdmin(session);
        validateMonth(month);
        return jdbc.transaction(connection -> {
            requireEmployee(connection, empId);
            SalaryRecord record = salaries.findByEmpIdAndMonth(connection, empId, month);
            if (record == null) throw new ValidationException("salary.notFound");
            return record;
        });
    }

    /** 管理员：录入一条薪资并落库。 */
    public SalaryRecord add(Session session, int empId, String month,
                            BigDecimal base, BigDecimal bonus, BigDecimal deduction) {
        EmployeeService.requireAdmin(session);
        validateMonth(month);
        SalaryRecord record = buildRecord(empId, month, base, bonus, deduction);
        return jdbc.transaction(connection -> {
            requireEmployee(connection, empId);
            salaries.insert(connection, record);
            SalaryRecord saved = salaries.findByEmpIdAndMonth(connection, empId, month);
            return saved == null ? record : saved;
        });
    }

    /** 管理员：修改某员工某月薪资，重新计算实发。 */
    public SalaryRecord update(Session session, int empId, String month,
                               BigDecimal base, BigDecimal bonus, BigDecimal deduction) {
        EmployeeService.requireAdmin(session);
        validateMonth(month);
        SalaryRecord record = buildRecord(empId, month, base, bonus, deduction);
        return jdbc.transaction(connection -> {
            requireEmployee(connection, empId);
            SalaryRecord existing = salaries.findByEmpIdAndMonth(connection, empId, month);
            if (existing == null) throw new ValidationException("salary.notFound");
            salaries.update(connection, empId, month, record);
            SalaryRecord saved = salaries.findByEmpIdAndMonth(connection, empId, month);
            return saved == null ? record : saved;
        });
    }

    /** 管理员：删除某员工某月薪资。 */
    public void delete(Session session, int empId, String month) {
        EmployeeService.requireAdmin(session);
        validateMonth(month);
        jdbc.transaction(connection -> {
            requireEmployee(connection, empId);
            SalaryRecord existing = salaries.findByEmpIdAndMonth(connection, empId, month);
            if (existing == null) throw new ValidationException("salary.notFound");
            salaries.delete(connection, empId, month);
            return null;
        });
    }

    private SalaryRecord buildRecord(int empId, String month, BigDecimal base,
                                     BigDecimal bonus, BigDecimal deduction) {
        SalaryRecord record = new SalaryRecord();
        record.setEmployeeId(empId);
        record.setSalaryMonth(month);
        record.setBaseSalary(base);
        record.setBonus(bonus == null ? BigDecimal.ZERO : bonus);
        record.setDeduction(deduction == null ? BigDecimal.ZERO : deduction);
        try {
            calculator.calculate(record);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("salary.invalidInput");
        }
        return record;
    }

    private void requireEmployee(Connection connection, int empId) throws SQLException {
        if (empId < 1) throw new ValidationException("validation.id");
        Employee employee = employees.find(connection, empId, false);
        if (employee == null) throw new ValidationException("salary.employeeNotFound");
    }

    private void requireOwnSalary(Session session) {
        if (!PermissionGuard.isAllowed(session, Permission.VIEW_OWN_SALARY)) {
            throw new ValidationException("validation.forbidden");
        }
        if (session.empId() == null || session.empId() < 1) {
            throw new ValidationException("profile.unbound");
        }
    }

    private void validateMonth(String month) {
        if (month == null || !MONTH_PATTERN.matcher(month).matches()) {
            throw new ValidationException("salary.invalidMonth");
        }
    }
}
