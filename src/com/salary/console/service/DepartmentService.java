package com.salary.console.service;

import com.salary.console.dao.DepartmentDao;
import com.salary.console.db.DatabaseManager;
import com.salary.console.db.JdbcOperations;
import com.salary.console.model.Department;
import com.salary.console.model.Session;
import com.salary.console.validation.ValidationException;
import com.salary.console.validation.Validator;
import java.util.List;

/**
 * 部门业务服务。
 *
 * <p>负责管理员权限校验、部门名长度/空值校验、重名预检查，并把
 * DepartmentDao 包在 {@link JdbcOperations} 事务中。控制台只调用本类，不直接访问 DAO。</p>
 */
public final class DepartmentService {
    private final JdbcOperations jdbc;
    private final DepartmentDao departments = new DepartmentDao();

    public DepartmentService(DatabaseManager database) { jdbc = new JdbcOperations(database); }

    /** 查询全部部门，供员工表单和部门管理菜单使用。 */
    public List<Department> list(Session session) {
        EmployeeService.requireAdmin(session);
        return jdbc.transaction(departments::list);
    }

    /** 新增部门；空名/超长/重名分别抛出可翻译的 ValidationException。 */
    public int create(Session session, String name) {
        EmployeeService.requireAdmin(session);
        String valid = Validator.required(name, "department.name", 50);
        return jdbc.transaction(connection -> {
            if (departments.duplicate(connection, valid, 0)) throw new ValidationException("department.duplicate");
            return departments.insert(connection, valid);
        });
    }

    /** 修改部门名；先校验 ID 存在，再检查重名。 */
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

    /** 删除部门；有员工外键引用时由数据库报 1451，JdbcOperations 转成 department.inUse。 */
    public void delete(Session session, int id) {
        EmployeeService.requireAdmin(session);
        jdbc.transaction(connection -> {
            if (id < 1) throw new ValidationException("validation.id");
            if (!departments.delete(connection, id)) throw new ValidationException("department.notFound");
            return null;
        });
    }
}
