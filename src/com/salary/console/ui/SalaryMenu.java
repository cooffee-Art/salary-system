package com.salary.console.ui;

import com.salary.console.i18n.I18n;
import com.salary.console.model.Session;
import com.salary.console.salary.model.SalaryRecord;
import com.salary.console.salary.service.SalaryCalculator;
import com.salary.console.salary.util.SalaryHistoryFormatter;
import com.salary.console.salary.util.SalarySlipFormatter;
import com.salary.console.service.SalaryService;
import com.salary.console.validation.ValidationException;
import com.salary.console.validation.Validator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 薪资管理菜单。
 *
 * <p>管理员：录入、按员工/月份查询、查询员工历史、修改、删除；另提供不落库的试算。
 * 普通员工：{@link #showMySalary(Session)} 只读取本人历史与本人某月薪资。</p>
 */
public final class SalaryMenu {

    private final InputReader input;
    private final SalaryService salaryService;
    private final SalaryCalculator calculator = new SalaryCalculator();

    public SalaryMenu(InputReader input, SalaryService salaryService) {
        this.input = input;
        this.salaryService = salaryService;
    }

    public boolean canUseDatabase() {
        return salaryService != null;
    }

    public void run(Session session) {
        List<MenuItem> items = new ArrayList<>();
        if (salaryService != null) {
            items.add(new MenuItem("record", "salary.record", () -> record(session)));
            items.add(new MenuItem("view", "salary.view", () -> viewSingle(session)));
            items.add(new MenuItem("history", "salary.history", () -> history(session)));
            items.add(new MenuItem("update", "salary.update", () -> update(session)));
            items.add(new MenuItem("delete", "salary.delete", () -> delete(session)));
        }
        items.add(new MenuItem("calculate", "salary.calculate", this::calculate));

        while (true) {
            MenuItem selected = new Menu("menu.salary", items, input).select();
            if (selected == null) {
                return;
            }
            execute(selected.action());
        }
    }

    /** 管理员：录入、计算并写入 sys_salary。 */
    private void record(Session session) {
        int employeeId = readEmployeeId();
        String month = readMonth();
        SalaryRecord record = readRecord(employeeId, month);
        SalaryRecord saved = salaryService.add(session, employeeId, month,
                record.getBaseSalary(), record.getBonus(), record.getDeduction());
        System.out.println(I18n.get("salary.saved", saved.getId()));
        System.out.println(SalarySlipFormatter.format(saved));
    }

    /** 管理员：按员工 + 月份查询一条薪资。 */
    private void viewSingle(Session session) {
        int employeeId = readEmployeeId();
        String month = readMonth();
        SalaryRecord record = salaryService.find(session, employeeId, month);
        System.out.println(SalarySlipFormatter.format(record));
    }

    /** 管理员：查询某员工全部月度历史。 */
    private void history(Session session) {
        int employeeId = readEmployeeId();
        List<SalaryRecord> records = salaryService.history(session, employeeId);
        System.out.println(SalaryHistoryFormatter.format(records));
    }

    /** 管理员：修改某员工某月薪资。 */
    private void update(Session session) {
        int employeeId = readEmployeeId();
        String month = readMonth();
        SalaryRecord record = readRecord(employeeId, month);
        SalaryRecord saved = salaryService.update(session, employeeId, month,
                record.getBaseSalary(), record.getBonus(), record.getDeduction());
        System.out.println(I18n.get("salary.updated"));
        System.out.println(SalarySlipFormatter.format(saved));
    }

    /** 管理员：删除某员工某月薪资。 */
    private void delete(Session session) {
        int employeeId = readEmployeeId();
        String month = readMonth();
        if (input.readInt("common.confirm", 0, 1) == 0) {
            return;
        }
        salaryService.delete(session, employeeId, month);
        System.out.println(I18n.get("salary.deleted"));
    }

    /** 普通员工：查看本人历史；可继续查看本人某月工资条。 */
    public void showMySalary(Session session) {
        List<SalaryRecord> records = salaryService.myHistory(session);
        System.out.println(SalaryHistoryFormatter.format(records));
        if (input.readInt("salary.myViewMonth", 0, 1) == 1) {
            String month = readMonth();
            SalaryRecord record = salaryService.myFind(session, month);
            System.out.println(SalarySlipFormatter.format(record));
        }
    }

    /** 不写库的试算，便于没有 MySQL 时演示公式和工资条。 */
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

    private int readEmployeeId() {
        return Validator.positiveId(input.readLine("salary.employeeIdPrompt"));
    }

    private SalaryRecord readRecord(int employeeId, String month) {
        SalaryRecord record = new SalaryRecord();
        record.setEmployeeId(employeeId);
        record.setSalaryMonth(month);
        record.setBaseSalary(readMoney("salary.basePrompt"));
        record.setBonus(readMoney("salary.bonusPrompt"));
        record.setDeduction(readMoney("salary.deductionPrompt"));
        return record;
    }

    private String readMonth() {
        while (true) {
            String month = input.readLine("salary.monthPrompt");
            if (month.matches("\\d{4}-(0[1-9]|1[0-2])")) {
                return month;
            }
            System.out.println(I18n.get("salary.invalidMonth"));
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

    private void execute(Runnable action) {
        try {
            action.run();
        } catch (ValidationException exception) {
            printValidation(exception);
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
