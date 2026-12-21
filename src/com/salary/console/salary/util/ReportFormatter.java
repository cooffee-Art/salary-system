package com.salary.console.salary.util;

import com.salary.console.i18n.I18n;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

/**
 * 部门月度报表格式化工具。
 *
 * <p>接收一组部门汇总数据，输出带边框、表头、合计行的文本表格。
 * 金额带千分位并保留两位小数；中文按显示宽度对齐；文案走 I18n。
 * 纯展示工具，数据库 GROUP BY 查询由 SalaryDao 完成。</p>
 */
public final class ReportFormatter {

    private static final int DEPT_WIDTH = 16;
    private static final int HEADCOUNT_WIDTH = 10;
    private static final int AMOUNT_WIDTH = 18;

    private static final int[] WIDTHS = {
            DEPT_WIDTH, HEADCOUNT_WIDTH, AMOUNT_WIDTH, AMOUNT_WIDTH, AMOUNT_WIDTH, AMOUNT_WIDTH
    };

    private ReportFormatter() {
        // 工具类，禁止实例化
    }

    /**
     * 使用当前 {@link I18n} 语言格式化部门月度报表。
     *
     * @param rows 部门汇总数据，null 视为空列表
     * @return 可直接打印的多行文本
     */
    public static String format(List<DeptSummary> rows) {
        List<DeptSummary> data = rows == null ? List.of() : rows;

        String[] headers = {
                I18n.get("salary.report.dept"),
                I18n.get("salary.report.headcount"),
                I18n.get("salary.report.totalBase"),
                I18n.get("salary.report.totalBonus"),
                I18n.get("salary.report.totalDeduction"),
                I18n.get("salary.report.totalActual")
        };

        StringBuilder builder = new StringBuilder();
        builder.append(border()).append(System.lineSeparator());
        builder.append(titleRow(I18n.get("salary.report.title"))).append(System.lineSeparator());
        builder.append(border()).append(System.lineSeparator());
        builder.append(headerRow(headers)).append(System.lineSeparator());
        builder.append(border()).append(System.lineSeparator());

        if (data.isEmpty()) {
            builder.append(emptyRow()).append(System.lineSeparator());
        } else {
            for (DeptSummary row : data) {
                builder.append(dataRow(row)).append(System.lineSeparator());
            }
            builder.append(border()).append(System.lineSeparator());
            builder.append(totalRow(data)).append(System.lineSeparator());
        }

        builder.append(border());
        return builder.toString();
    }

    // ------------------------------------------------------------------
    // 行拼装
    // ------------------------------------------------------------------

    /** 生成居中的报表标题行。 */
    private static String titleRow(String title) {
        return String.format("| %s |", TextAlign.center(title, innerWidth()));
    }

    /** 生成表头行，各列按 WIDTHS 居中。 */
    private static String headerRow(String[] headers) {
        StringBuilder row = new StringBuilder("| ");
        for (int i = 0; i < headers.length; i++) {
            if (i > 0) {
                row.append(" | ");
            }
            row.append(TextAlign.center(headers[i], WIDTHS[i]));
        }
        return row.append(" |").toString();
    }

    /** 生成一个部门的汇总数据行。 */
    private static String dataRow(DeptSummary row) {
        return String.format(
                "| %s | %s | %s | %s | %s | %s |",
                TextAlign.padRight(row.getDeptName(), DEPT_WIDTH),
                TextAlign.padLeft(String.valueOf(row.getHeadcount()), HEADCOUNT_WIDTH),
                TextAlign.padLeft(money(row.getTotalBase()), AMOUNT_WIDTH),
                TextAlign.padLeft(money(row.getTotalBonus()), AMOUNT_WIDTH),
                TextAlign.padLeft(money(row.getTotalDeduction()), AMOUNT_WIDTH),
                TextAlign.padLeft(money(row.getTotalActual()), AMOUNT_WIDTH));
    }

    /** 汇总所有部门人数与金额，生成末尾 Total 行。 */
    private static String totalRow(List<DeptSummary> data) {
        int headcount = data.stream().mapToInt(DeptSummary::getHeadcount).sum();
        BigDecimal base = sum(data, DeptSummary::getTotalBase);
        BigDecimal bonus = sum(data, DeptSummary::getTotalBonus);
        BigDecimal deduction = sum(data, DeptSummary::getTotalDeduction);
        BigDecimal actual = sum(data, DeptSummary::getTotalActual);

        return String.format(
                "| %s | %s | %s | %s | %s | %s |",
                TextAlign.padRight(I18n.get("salary.report.total"), DEPT_WIDTH),
                TextAlign.padLeft(String.valueOf(headcount), HEADCOUNT_WIDTH),
                TextAlign.padLeft(money(base), AMOUNT_WIDTH),
                TextAlign.padLeft(money(bonus), AMOUNT_WIDTH),
                TextAlign.padLeft(money(deduction), AMOUNT_WIDTH),
                TextAlign.padLeft(money(actual), AMOUNT_WIDTH));
    }

    /** 无部门数据时的居中空提示行。 */
    private static String emptyRow() {
        return String.format("| %s |", TextAlign.center(I18n.get("salary.report.empty"), innerWidth()));
    }

    /** 生成 +---+ 边框；每列宽度额外加两个空格作为内边距。 */
    private static String border() {
        StringBuilder border = new StringBuilder("+");
        for (int width : WIDTHS) {
            border.append("-".repeat(width + 2)).append("+");
        }
        return border.toString();
    }

    /** 计算表格内容总显示宽度（用于标题/空行居中）。 */
    private static int innerWidth() {
        int width = 0;
        for (int columnWidth : WIDTHS) {
            width += columnWidth;
        }
        return width + 3 * (WIDTHS.length - 1);
    }

    // ------------------------------------------------------------------
    // 金额与汇总
    // ------------------------------------------------------------------

    /** 按传入 getter 对某金额列求和；null 值跳过。 */
    private static BigDecimal sum(
            List<DeptSummary> data,
            java.util.function.Function<DeptSummary, BigDecimal> getter) {
        BigDecimal total = BigDecimal.ZERO;
        for (DeptSummary row : data) {
            BigDecimal value = getter.apply(row);
            if (value != null) {
                total = total.add(value);
            }
        }
        return total;
    }

    /** 千分位 + 两位小数金额格式；null 按 0.00 显示。 */
    private static String money(BigDecimal value) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        return String.format(Locale.US, "%,.2f", amount.setScale(2, RoundingMode.HALF_UP));
    }

    // ------------------------------------------------------------------
    // DTO
    // ------------------------------------------------------------------

    /** 部门月度汇总数据（简单 DTO，避免 Map 的弱类型取值）。 */
    public static final class DeptSummary {

        private final String deptName;
        private final int headcount;
        private final BigDecimal totalBase;
        private final BigDecimal totalBonus;
        private final BigDecimal totalDeduction;
        private final BigDecimal totalActual;

        public DeptSummary(String deptName,
                           int headcount,
                           BigDecimal totalBase,
                           BigDecimal totalBonus,
                           BigDecimal totalDeduction,
                           BigDecimal totalActual) {
            this.deptName = deptName;
            this.headcount = headcount;
            this.totalBase = totalBase;
            this.totalBonus = totalBonus;
            this.totalDeduction = totalDeduction;
            this.totalActual = totalActual;
        }

        public String getDeptName() {
            return deptName;
        }

        public int getHeadcount() {
            return headcount;
        }

        public BigDecimal getTotalBase() {
            return totalBase;
        }

        public BigDecimal getTotalBonus() {
            return totalBonus;
        }

        public BigDecimal getTotalDeduction() {
            return totalDeduction;
        }

        public BigDecimal getTotalActual() {
            return totalActual;
        }
    }
}
