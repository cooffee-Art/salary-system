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
 *
 * <p>交互流程：读取月份 → SalaryDao 执行 GROUP BY 聚合 → 将 Map 结果转换为
 * {@link DeptSummary} → ReportFormatter 输出终端表格。只读操作，不修改数据库。</p>
 */
public final class ReportMenu {

    private final InputReader input;
    private final SalaryDao salaryDao;

    public ReportMenu(InputReader input, SalaryDao salaryDao) {
        this.input = input;
        this.salaryDao = salaryDao;
    }

    /** 读取月份并输出报表；数据库异常转成 ValidationException 提示。 */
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

    /** 把 JDBC 返回的 Map 转换成强类型 DeptSummary，缺失金额按 0 处理。 */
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

    /** MySQL 聚合列可能是 BigDecimal/Long/其它 Number，统一转 BigDecimal。 */
    private BigDecimal money(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        return new BigDecimal(value.toString());
    }

    /** 循环读取 yyyy-MM 格式的报表月份。 */
    private String readMonth() {
        while (true) {
            String month = input.readLine("salary.report.monthPrompt");
            if (month.matches("\\d{4}-(0[1-9]|1[0-2])")) {
                return month;
            }
            System.out.println(I18n.get("salary.invalidMonth"));
        }
    }

    /** 统一打印业务异常；与其它菜单保持相同的本地化格式。 */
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
