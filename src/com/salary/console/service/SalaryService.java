package com.salary.console.service;

import com.salary.console.dao.SalaryDao;
import com.salary.console.db.DatabaseManager;
import com.salary.console.db.JdbcOperations;
import com.salary.console.model.Session;
import com.salary.console.salary.model.SalaryRecord;
import com.salary.console.validation.ValidationException;

import java.util.regex.Pattern;

/**
 * 薪资业务服务：负责权限、会话绑定、月份格式与查询编排。
 *
 * <p>UI（{@code SalaryMenu}）只负责读输入和打印结果，
 * 这样"我的薪资"可以脱离控制台输入做白盒/JDBC 测试。</p>
 */
public final class SalaryService {

    private static final Pattern MONTH_PATTERN =
            Pattern.compile("\\d{4}-(0[1-9]|1[0-2])");

    private final JdbcOperations jdbc;
    private final SalaryDao salaryDao;

    public SalaryService(DatabaseManager database) {
        this.jdbc = new JdbcOperations(database);
        this.salaryDao = new SalaryDao();
    }

    /**
     * 查询当前登录员工本人某月的薪资。
     *
     * <p>只使用 {@link Session#empId()}，方法签名不接受员工 ID，
     * 因此调用方无法指定查询他人。</p>
     *
     * @param session 当前会话（必须绑定员工）
     * @param month   月份，格式 yyyy-MM
     * @return 本人的薪资记录
     * @throws ValidationException 无权限 / 未绑定员工 / 月份格式错误 / 该月无记录
     */
    public SalaryRecord findOwnSalary(Session session, String month) {
        if (!PermissionGuard.isAllowed(session, Permission.VIEW_OWN_SALARY)) {
            throw new ValidationException("validation.forbidden");
        }

        Integer empId = session.empId();
        if (empId == null || empId < 1) {
            throw new ValidationException("profile.unbound");
        }

        String normalizedMonth = normalizeMonth(month);
        SalaryRecord record = jdbc.transaction(connection ->
                salaryDao.findByEmpIdAndMonth(connection, empId, normalizedMonth));

        if (record == null) {
            throw new ValidationException("salary.notFound");
        }
        return record;
    }

    /** 校验并规范化月份；非法格式抛 {@code salary.invalidMonth}。 */
    private String normalizeMonth(String month) {
        String normalized = month == null ? "" : month.trim();
        if (!MONTH_PATTERN.matcher(normalized).matches()) {
            throw new ValidationException("salary.invalidMonth");
        }
        return normalized;
    }
}
