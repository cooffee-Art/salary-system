package com.salary.console;

import com.salary.console.config.DatabaseConfig;
import com.salary.console.dao.SalaryDao;
import com.salary.console.db.DatabaseManager;
import com.salary.console.salary.model.SalaryRecord;
import com.salary.console.salary.service.SalaryCalculator;
import com.salary.console.salary.util.ReportFormatter;
import com.salary.console.salary.util.ReportFormatter.DeptSummary;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static com.salary.console.TestSupport.check;
import static com.salary.console.TestSupport.fails;
import static com.salary.console.TestSupport.report;

/**
 * SalaryDao 的 JDBC 集成测试（无测试框架，main 直接跑）。
 *
 * <p>只能在名称以 {@code salary_console_test_} 开头的专用测试库运行；
 * 测试数据使用 2099-01 / 2099-02 两个"未来月份"，结束后会清理。</p>
 *
 * <p>覆盖：</p>
 * <ol>
 *   <li>正常插入 + 按员工/月份查询；</li>
 *   <li>同一员工同一月份重复插入 → ValidationException(salary.duplicate)；</li>
 *   <li>多部门、多月份数据下的部门月度报表 SQL；</li>
 *   <li>报表聚合值与直接 SQL 汇总值一致。</li>
 * </ol>
 */
public final class SalaryJdbcTestMain {

    /** 测试专用未来月份，避免碰触 2019-2026 的真实演示数据。 */
    private static final String MONTH = "2099-01";
    private static final String OTHER_MONTH = "2099-02";

    /** 主流程：检查测试库 → 准备临时部门/员工 → 逐项断言 DAO 与报表。 */
    public static void main(String[] args) throws Exception {
        DatabaseManager database = new DatabaseManager(DatabaseConfig.load());
        try (Connection connection = database.getConnection()) {
            if (!connection.getCatalog().startsWith("salary_console_test_")) {
                throw new IllegalStateException("Use a dedicated salary_console_test_* database");
            }
        }

        SalaryDao dao = new SalaryDao(database);
        int devDept = 0;
        int finDept = 0;
        int e1 = 0;
        int e2 = 0;
        int e3 = 0;

        try {
            deleteSalaryByMonths(database, MONTH, OTHER_MONTH);

            long unique = Math.abs(System.nanoTime() % 1_000_000_000L);
            String suffix = String.format("%09d", unique);
            String devName = "Leo Dev " + suffix;
            String finName = "Leo Fin " + suffix;

            devDept = insertDepartment(database, devName);
            finDept = insertDepartment(database, finName);

            e1 = insertEmployee(database, devDept, "E971", "Leo A",
                    "leo" + suffix + "a@test.local", "139" + suffix.substring(0, 8));
            e2 = insertEmployee(database, devDept, "E972", "Leo B",
                    "leo" + suffix + "b@test.local", "138" + suffix.substring(0, 8));
            e3 = insertEmployee(database, finDept, "E973", "Leo C",
                    "leo" + suffix + "c@test.local", "137" + suffix.substring(0, 8));

            // 1) 正常插入 + 查询
            dao.insert(salary(e1, MONTH, "1000.10", "100.00", "10.10"));
            SalaryRecord saved = dao.findByEmpIdAndMonth(e1, MONTH);
            check(saved != null && saved.getId() > 0, "insert then find by employee/month");
            check(saved.getEmployeeId() == e1, "employee_id mapping");
            check(("E971").equals(saved.getEmpId()), "emp_no join mapping");
            check("Leo A".equals(saved.getEmpName()), "employee name join");
            check(new BigDecimal("1090.00").compareTo(saved.getActualSalary()) == 0, "actual pay persisted");

            // 2) 唯一键冲突：同一员工同一月份再次插入
            final int duplicateEmployeeId = e1;
            fails("salary.duplicate",
                    () -> dao.insert(salary(duplicateEmployeeId, MONTH, "1000.10", "100.00", "10.10")));
            check("Leo A".equals(saved.getEmpName()), "duplicate insert did not modify data");

            // 3) 多部门、多月份数据
            dao.insert(salary(e2, MONTH, "2000.20", "200.00", "0.00"));
            dao.insert(salary(e3, MONTH, "500.50", "0.00", "0.50"));
            dao.insert(salary(e1, OTHER_MONTH, "1100.00", "0.00", "0.00"));

            // 4) 部门月度报表
            List<Map<String, Object>> reportRows = dao.getDepartmentMonthlyReport(MONTH);
            check(reportRows.size() == 2, "report contains two departments");

            Map<String, Object> devRow = rowOf(reportRows, devName);
            check(devRow != null, "development department in report");
            check(count(devRow, "emp_count") == 2, "development headcount");
            check(amount(devRow, "total_base").compareTo(new BigDecimal("3000.30")) == 0, "development base total");
            check(amount(devRow, "total_bonus").compareTo(new BigDecimal("300.00")) == 0, "development bonus total");
            check(amount(devRow, "total_deduction").compareTo(new BigDecimal("10.10")) == 0, "development deduction total");
            check(amount(devRow, "total_actual").compareTo(new BigDecimal("3290.20")) == 0, "development actual total");

            Map<String, Object> finRow = rowOf(reportRows, finName);
            check(finRow != null, "finance department in report");
            check(count(finRow, "emp_count") == 1, "finance headcount");
            check(amount(finRow, "total_actual").compareTo(new BigDecimal("500.00")) == 0, "finance actual total");

            // 其他月份不应混入
            List<Map<String, Object>> otherRows = dao.getDepartmentMonthlyReport(OTHER_MONTH);
            check(otherRows.size() == 1, "other month has one department");
            check(amount(otherRows.get(0), "total_actual").compareTo(new BigDecimal("1100.00")) == 0,
                    "other month actual total");

            // 5) 报表聚合值 == 直接 SQL 汇总值
            BigDecimal[] sqlTotals = rawMonthTotals(database, MONTH);
            check(sqlTotals[0].compareTo(sumAmount(reportRows, "total_base")) == 0, "report base equals SQL sum");
            check(sqlTotals[1].compareTo(sumAmount(reportRows, "total_bonus")) == 0, "report bonus equals SQL sum");
            check(sqlTotals[2].compareTo(sumAmount(reportRows, "total_deduction")) == 0, "report deduction equals SQL sum");
            check(sqlTotals[3].compareTo(sumAmount(reportRows, "total_actual")) == 0, "report actual equals SQL sum");

            // 7) 按员工查询全部历史，按月份升序
            List<SalaryRecord> history = dao.findByEmployee(e1);
            check(history.size() == 2, "employee history contains both months");
            check(MONTH.equals(history.get(0).getSalaryMonth()), "history ordered by month ascending");
            check(OTHER_MONTH.equals(history.get(1).getSalaryMonth()), "history second month");

            // 8) 修改某员工某月薪资，实发重新计算
            SalaryRecord updated = salary(e1, MONTH, "1200.00", "100.00", "20.00");
            check(dao.update(e1, MONTH, updated), "update existing month returns true");
            SalaryRecord afterUpdate = dao.findByEmpIdAndMonth(e1, MONTH);
            check(new BigDecimal("1280.00").compareTo(afterUpdate.getActualSalary()) == 0,
                    "actual pay recalculated after update");
            check(dao.update(e1, "2099-03", updated) == false, "update missing month returns false");

            // 9) 删除某员工某月薪资；不存在返回 false
            check(dao.delete(e2, MONTH), "delete existing month returns true");
            check(dao.findByEmpIdAndMonth(e2, MONTH) == null, "deleted month is gone");
            check(dao.delete(e2, MONTH) == false, "delete missing month returns false");

            // 6) 用报表格式化器打印
            System.out.println("========== SalaryDao 部门月度报表（" + MONTH + "） ==========");
            System.out.println(ReportFormatter.format(toSummaries(reportRows)));

            report("Salary JDBC");
        } finally {
            try {
                deleteSalaryByMonths(database, MONTH, OTHER_MONTH);
                deleteByIds(database, "sys_employee", e1, e2, e3);
                deleteByIds(database, "sys_department", devDept, finDept);
            } catch (SQLException exception) {
                System.out.println("cleanup failed: " + exception.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------
    // 数据构造
    // ------------------------------------------------------------------

    /** 构造薪资测试记录；实发由 SalaryCalculator 在 Service 中计算。 */
    private static SalaryRecord salary(int employeeId, String month, String base, String bonus, String deduction) {
        SalaryRecord record = new SalaryRecord();
        record.setEmployeeId(employeeId);
        record.setSalaryMonth(month);
        record.setBaseSalary(new BigDecimal(base));
        record.setBonus(new BigDecimal(bonus));
        record.setDeduction(new BigDecimal(deduction));
        new SalaryCalculator().calculate(record);
        return record;
    }

    private static int insertDepartment(DatabaseManager database, String name) throws SQLException {
        String sql = "INSERT INTO sys_department(dept_name) VALUES(?)";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    private static int insertEmployee(DatabaseManager database, int deptId, String empNo, String name,
                                      String email, String phone) throws SQLException {
        String sql = "INSERT INTO sys_employee(emp_no,name,gender,email,phone,dept_id,hire_date,status) "
                + "VALUES(?,?,?,?,?,?,?,?)";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, empNo);
            statement.setString(2, name);
            statement.setString(3, "M");
            statement.setString(4, email);
            statement.setString(5, phone);
            statement.setInt(6, deptId);
            statement.setDate(7, java.sql.Date.valueOf("2024-01-01"));
            statement.setInt(8, 1);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    // ------------------------------------------------------------------
    // 查询辅助
    // ------------------------------------------------------------------

    private static Map<String, Object> rowOf(List<Map<String, Object>> rows, String deptName) {
        for (Map<String, Object> row : rows) {
            if (deptName.equals(row.get("dept_name"))) {
                return row;
            }
        }
        return null;
    }

    private static int count(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).intValue();
    }

    private static BigDecimal amount(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }

    private static BigDecimal sumAmount(List<Map<String, Object>> rows, String key) {
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> row : rows) {
            total = total.add(amount(row, key));
        }
        return total;
    }

    private static BigDecimal[] rawMonthTotals(DatabaseManager database, String month) throws SQLException {
        String sql = "SELECT COALESCE(SUM(base_pay),0), COALESCE(SUM(bonus),0), "
                + "COALESCE(SUM(deduction),0), COALESCE(SUM(actual_pay),0) "
                + "FROM sys_salary WHERE salary_month=?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, month);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return new BigDecimal[]{
                        result.getBigDecimal(1), result.getBigDecimal(2),
                        result.getBigDecimal(3), result.getBigDecimal(4)
                };
            }
        }
    }

    private static List<DeptSummary> toSummaries(List<Map<String, Object>> rows) {
        List<DeptSummary> summaries = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            summaries.add(new DeptSummary(
                    String.valueOf(row.get("dept_name")),
                    count(row, "emp_count"),
                    amount(row, "total_base"),
                    amount(row, "total_bonus"),
                    amount(row, "total_deduction"),
                    amount(row, "total_actual")));
        }
        return summaries;
    }

    // ------------------------------------------------------------------
    // 清理
    // ------------------------------------------------------------------

    private static void deleteSalaryByMonths(DatabaseManager database, String... months) throws SQLException {
        if (months.length == 0) {
            return;
        }
        String placeholders = String.join(",", Collections.nCopies(months.length, "?"));
        String sql = "DELETE FROM sys_salary WHERE salary_month IN (" + placeholders + ")";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < months.length; i++) {
                statement.setString(i + 1, months[i]);
            }
            statement.executeUpdate();
        }
    }

    private static void deleteByIds(DatabaseManager database, String table, int... ids) throws SQLException {
        List<Integer> validIds = new ArrayList<>();
        for (int id : ids) {
            if (id > 0) {
                validIds.add(id);
            }
        }
        if (validIds.isEmpty()) {
            return;
        }
        String placeholders = String.join(",", Collections.nCopies(validIds.size(), "?"));
        String sql = "DELETE FROM " + table + " WHERE id IN (" + placeholders + ")";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < validIds.size(); i++) {
                statement.setInt(i + 1, validIds.get(i));
            }
            statement.executeUpdate();
        }
    }
}
