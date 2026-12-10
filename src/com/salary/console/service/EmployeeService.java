package com.salary.console.service;

import com.salary.console.dao.DepartmentDao;
import com.salary.console.dao.EmployeeDao;
import com.salary.console.db.DatabaseManager;
import com.salary.console.db.JdbcOperations;
import com.salary.console.model.*;
import com.salary.console.validation.ValidationException;
import com.salary.console.validation.Validator;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

public final class EmployeeService {
    private final JdbcOperations jdbc;
    private final EmployeeDao employees = new EmployeeDao();
    private final DepartmentDao departments = new DepartmentDao();

    public EmployeeService(DatabaseManager database) { jdbc = new JdbcOperations(database); }

    public EmployeePage search(Session session, String keyword, Integer deptId, int page, int size) {
        requireAdmin(session);
        if (deptId != null && deptId < 1) throw new ValidationException("validation.id");
        return jdbc.transaction(connection -> employees.search(connection,
                keyword == null ? "" : keyword.strip(), deptId, Math.max(1, page), Math.max(1, Math.min(100, size))));
    }

    public Employee find(Session session, int id) {
        requireAdmin(session);
        return jdbc.transaction(connection -> requireEmployee(connection, id, false));
    }

    /** 自助查询只使用登录会话中的员工绑定，不接收外部员工 ID。 */
    public Employee findOwnProfile(Session session) {
        if (!PermissionGuard.isAllowed(session, Permission.VIEW_OWN_PROFILE)) {
            throw new ValidationException("validation.forbidden");
        }
        if (session.empId() == null || session.empId() < 1) {
            throw new ValidationException("profile.unbound");
        }
        return jdbc.transaction(connection -> {
            Employee employee = employees.find(connection, session.empId(), false);
            if (employee == null) throw new ValidationException("profile.notFound");
            return employee;
        });
    }

    public Employee create(Session session, Employee request) {
        requireAdmin(session);
        Employee employee = validate(request);
        return jdbc.transaction(connection -> {
            checkReferences(connection, employee, 0);
            int id = employees.insert(connection, employee);
            return employees.find(connection, id, false);
        });
    }

    public Employee update(Session session, int id, Employee request) {
        requireAdmin(session);
        Employee employee = validate(request);
        return jdbc.transaction(connection -> {
            requireEmployee(connection, id, true);
            checkReferences(connection, employee, id);
            employees.update(connection, id, employee);
            return employees.find(connection, id, false);
        });
    }

    /** 返回 true 表示离职保留，false 表示物理删除。 */
    public boolean delete(Session session, int id) {
        requireAdmin(session);
        return jdbc.transaction(connection -> {
            requireEmployee(connection, id, true);
            boolean retire = employees.hasSalaryOrUnknown(connection, id);
            employees.deleteOrRetire(connection, id, retire);
            return retire;
        });
    }

    private Employee requireEmployee(Connection connection, int id, boolean lock) throws SQLException {
        if (id < 1) throw new ValidationException("validation.id");
        Employee result = employees.find(connection, id, lock);
        if (result == null) throw new ValidationException("employee.notFound");
        return result;
    }

    private void checkReferences(Connection connection, Employee employee, int excludedId) throws SQLException {
        if (!departments.exists(connection, employee.deptId())) throw new ValidationException("department.notFound");
        if (employees.duplicate(connection, employee, excludedId)) throw new ValidationException("employee.duplicate");
    }

    private Employee validate(Employee request) {
        if (request == null) throw new ValidationException("employee.invalid");
        String empNo = Validator.required(request.empNo(), "employee.empNo", 20);
        String name = Validator.required(request.name(), "employee.name", 50);
        String email = Validator.email(request.email());
        String phone = Validator.phone(request.phone());
        if (request.deptId() < 1) throw new ValidationException("validation.fieldRequired", "employee.department");
        if (request.status() != 0 && request.status() != 1) throw new ValidationException("validation.status");
        if (request.gender() != null && !request.gender().equals("M") && !request.gender().equals("F"))
            throw new ValidationException("validation.gender");
        if (request.hireDate() != null && request.hireDate().isAfter(LocalDate.now()))
            throw new ValidationException("validation.futureDate");
        if (request.leaveDate() != null) {
            if (request.leaveDate().isAfter(LocalDate.now())) throw new ValidationException("validation.futureDate");
            if (request.hireDate() != null && request.leaveDate().isBefore(request.hireDate()))
                throw new ValidationException("validation.leaveBeforeHire");
        }
        return new Employee(0, empNo, name, request.gender(), email, phone, request.deptId(),
                request.hireDate(), request.leaveDate(), request.status(), null);
    }

    public static void requireAdmin(Session session) {
        if (session == null || session.role() != Role.ADMIN) throw new ValidationException("validation.forbidden");
    }
}
