package com.salary.console.service;

import com.salary.console.dao.DepartmentDao;
import com.salary.console.db.DatabaseManager;
import com.salary.console.db.JdbcOperations;
import com.salary.console.model.Department;
import com.salary.console.model.Session;
import com.salary.console.validation.ValidationException;
import com.salary.console.validation.Validator;
import java.util.List;

public final class DepartmentService {
    private final JdbcOperations jdbc;
    private final DepartmentDao departments = new DepartmentDao();

    public DepartmentService(DatabaseManager database) { jdbc = new JdbcOperations(database); }

    public List<Department> list(Session session) {
        EmployeeService.requireAdmin(session);
        return jdbc.transaction(departments::list);
    }

    public int create(Session session, String name) {
        EmployeeService.requireAdmin(session);
        String valid = Validator.required(name, "department.name", 50);
        return jdbc.transaction(connection -> {
            if (departments.duplicate(connection, valid, 0)) throw new ValidationException("department.duplicate");
            return departments.insert(connection, valid);
        });
    }

    public void update(Session session, int id, String name) {
        EmployeeService.requireAdmin(session);
        String valid = Validator.required(name, "department.name", 50);
        jdbc.transaction(connection -> {
            if (id < 1) throw new ValidationException("validation.id");
            if (!departments.exists(connection, id)) throw new ValidationException("department.notFound");
            if (departments.duplicate(connection, valid, id)) throw new ValidationException("department.duplicate");
            if (!departments.update(connection, id, valid)) throw new ValidationException("department.notFound");
            return null;
        });
    }

    public void delete(Session session, int id) {
        EmployeeService.requireAdmin(session);
        jdbc.transaction(connection -> {
            if (id < 1) throw new ValidationException("validation.id");
            if (!departments.delete(connection, id)) throw new ValidationException("department.notFound");
            return null;
        });
    }
}
