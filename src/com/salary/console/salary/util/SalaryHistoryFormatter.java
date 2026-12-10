package com.salary.console.salary.util;

import com.salary.console.i18n.I18n;
import com.salary.console.salary.model.SalaryRecord;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

/**
 * 员工月度薪资历史格式化工具。
 *
 * <p>按月份升序输出文本表格：月份、基本工资、奖金、扣款、实发工资，末尾附合计行；
 * 金额带千分位并保留两位小数，中文按显示宽度对齐，文案走 I18n。</p>
 */
public final class SalaryHistoryFormatter {

    private static final int MONTH_WIDTH = 12;
    private static final int AMOUNT_WIDTH = 16;

    private static final int[] WIDTHS = {MONTH_WIDTH, AMOUNT_WIDTH, AMOUNT_WIDTH, AMOUNT_WIDTH, AMOUNT_WIDTH};

    private SalaryHistoryFormatter() {
    }

    public static String format(List<SalaryRecord> records) {
        List<SalaryRecord> data = records == null ? List.of() : records;

        String[] headers = {
                I18n.get("salary.history.month"),
                I18n.get("salary.slip.base"),
                I18n.get("salary.slip.bonus"),
                I18n.get("salary.slip.deduction"),
                I18n.get("salary.slip.actual")
        };

        StringBuilder builder = new StringBuilder();
        builder.append(border()).append(System.lineSeparator());
        builder.append(titleRow(I18n.get("salary.history.title"))).append(System.lineSeparator());
        builder.append(border()).append(System.lineSeparator());
        builder.append(headerRow(headers)).append(System.lineSeparator());
        builder.append(border()).append(System.lineSeparator());

        if (data.isEmpty()) {
            builder.append(emptyRow()).append(System.lineSeparator());
        } else {
            for (SalaryRecord row : data) {
                builder.append(dataRow(row)).append(System.lineSeparator());
            }
            builder.append(border()).append(System.lineSeparator());
            builder.append(totalRow(data));
        }

        builder.append(System.lineSeparator()).append(border());
        return builder.toString();
    }

    private static String titleRow(String title) {
        return String.format("| %s |", TextAlign.center(title, innerWidth()));
    }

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

    private static String dataRow(SalaryRecord row) {
        return String.format(
                "| %s | %s | %s | %s | %s |",
                TextAlign.padRight(row.getSalaryMonth(), MONTH_WIDTH),
                TextAlign.padLeft(money(row.getBaseSalary()), AMOUNT_WIDTH),
                TextAlign.padLeft(money(row.getBonus()), AMOUNT_WIDTH),
                TextAlign.padLeft(money(row.getDeduction()), AMOUNT_WIDTH),
                TextAlign.padLeft(money(row.getActualSalary()), AMOUNT_WIDTH));
    }

    private static String totalRow(List<SalaryRecord> data) {
        BigDecimal base = sum(data, SalaryRecord::getBaseSalary);
        BigDecimal bonus = sum(data, SalaryRecord::getBonus);
        BigDecimal deduction = sum(data, SalaryRecord::getDeduction);
        BigDecimal actual = sum(data, SalaryRecord::getActualSalary);
        return String.format(
                "| %s | %s | %s | %s | %s |",
                TextAlign.padRight(I18n.get("salary.report.total"), MONTH_WIDTH),
                TextAlign.padLeft(money(base), AMOUNT_WIDTH),
                TextAlign.padLeft(money(bonus), AMOUNT_WIDTH),
                TextAlign.padLeft(money(deduction), AMOUNT_WIDTH),
                TextAlign.padLeft(money(actual), AMOUNT_WIDTH));
    }

    private static String emptyRow() {
        return String.format("| %s |", TextAlign.center(I18n.get("salary.report.empty"), innerWidth()));
    }

    private static String border() {
        StringBuilder border = new StringBuilder("+");
        for (int width : WIDTHS) {
            border.append("-".repeat(width + 2)).append("+");
        }
        return border.toString();
    }

    private static int innerWidth() {
        int width = 0;
        for (int columnWidth : WIDTHS) {
            width += columnWidth;
        }
        return width + 3 * (WIDTHS.length - 1);
    }

    private static BigDecimal sum(List<SalaryRecord> data,
                                 java.util.function.Function<SalaryRecord, BigDecimal> getter) {
        BigDecimal total = BigDecimal.ZERO;
        for (SalaryRecord row : data) {
            BigDecimal value = getter.apply(row);
            if (value != null) {
                total = total.add(value);
            }
        }
        return total;
    }

    private static String money(BigDecimal value) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        return String.format(Locale.US, "%,.2f", amount.setScale(2, RoundingMode.HALF_UP));
    }
}
