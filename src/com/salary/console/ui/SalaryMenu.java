package com.salary.console.ui;

import com.salary.console.i18n.I18n;
import com.salary.console.salary.model.SalaryRecord;
import com.salary.console.salary.service.SalaryCalculator;
import com.salary.console.salary.util.SalarySlipFormatter;

import java.math.BigDecimal;
import java.util.List;

/**
 * 薪资计算子菜单：录入一条薪资记录，计算实发工资并打印工资条。
 * JDBC 持久化由薪资模块后续接入。
 */
public final class SalaryMenu {

    private final InputReader input;
    private final SalaryCalculator calculator = new SalaryCalculator();

    public SalaryMenu(InputReader input) {
        this.input = input;
    }

    public void run() {
        while (true) {
            MenuItem selected = new Menu(
                    "menu.salary",
                    List.of(new MenuItem("calculate", "salary.calculate", this::calculate)),
                    input
            ).select();
            if (selected == null) {
                return;
            }
            selected.action().run();
        }
    }

    private void calculate() {
        SalaryRecord record = new SalaryRecord();
        record.setEmpId(input.readLine("salary.empIdPrompt"));
        record.setEmpName(input.readLine("salary.empNamePrompt"));
        record.setBaseSalary(readMoney("salary.basePrompt"));
        record.setBonus(readMoney("salary.bonusPrompt"));
        record.setDeduction(readMoney("salary.deductionPrompt"));

        try {
            calculator.calculate(record);
            System.out.println(SalarySlipFormatter.format(record));
        } catch (IllegalArgumentException exception) {
            System.out.println(I18n.get(
                    "salary.calculationFailed",
                    I18n.get("salary.invalidInput")
            ));
        }
    }

    private BigDecimal readMoney(String promptKey) {
        while (true) {
            String value = input.readLine(promptKey);
            if (value.isBlank()) {
                return BigDecimal.ZERO;
            }
            try {
                return new BigDecimal(value);
            } catch (NumberFormatException exception) {
                System.out.println(I18n.get("salary.invalidAmount"));
            }
        }
    }
}
