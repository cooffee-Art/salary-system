package com.salary.console.ui;

import com.salary.console.dao.SalaryDao;
import com.salary.console.i18n.I18n;
import com.salary.console.salary.util.ReportFormatter;
import com.salary.console.salary.util.ReportFormatter.DeptSummary;
import com.salary.console.validation.ValidationException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 管理员部门月度报表：输入月份，按部门聚合人数与金额。
 */
public final class ReportMenu {

    private final InputReader input;
    private final SalaryDao salaryDao;

    public ReportMenu(InputReader input, SalaryDao salaryDao) {
        this.input = input;
        this.salaryDao = salaryDao;
    }

    public void run() {
        String month = readMonth();
        try {
            List<Map<String, Object>> rows = salaryDao.getDepartmentMonthlyReport(month);
            List<DeptSummary> summaries = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                summaries.add(toSummary(row));
            }
            System.out.println(ReportFormatter.format(summaries));
        } catch (ValidationException exception) {
            printValidation(exception);
        }
    }

    private DeptSummary toSummary(Map<String, Object> row) {
        String deptName = String.valueOf(row.get("dept_name"));
        int headcount = row.get("emp_count") instanceof Number number ? number.intValue() : 0;
        return new DeptSummary(
                deptName,
                headcount,
                money(row.get("total_base")),
                money(row.get("total_bonus")),
                money(row.get("total_deduction")),
                money(row.get("total_actual"))
        );
    }

    private BigDecimal money(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        return new BigDecimal(value.toString());
    }

    private String readMonth() {
        while (true) {
            String month = input.readLine("salary.report.monthPrompt");
            if (month.matches("\\d{4}-(0[1-9]|1[0-2])")) {
                return month;
            }
            System.out.println(I18n.get("salary.invalidMonth"));
        }
    }

    private void printValidation(ValidationException exception) {
        Object[] arguments = exception.arguments();
        for (int index = 0; index < arguments.length; index++) {
            if (arguments[index] instanceof String key) {
                arguments[index] = I18n.get(key);
            }
        }
        System.out.println(I18n.get(exception.key(), arguments));
    }
}
