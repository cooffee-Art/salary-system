package com.salary.console.ui;

import com.salary.console.dao.SalaryDao;
import com.salary.console.i18n.I18n;
import com.salary.console.model.Session;
import com.salary.console.salary.model.SalaryRecord;
import com.salary.console.salary.service.SalaryCalculator;
import com.salary.console.salary.util.SalarySlipFormatter;
import com.salary.console.service.SalaryService;
import com.salary.console.validation.ValidationException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 薪资管理菜单：管理员可录入并保存薪资、按员工/月份查询，也可以只做试算；
 * 普通员工通过 {@link #showMySalary(Session)} 只查询本人记录。
 */
public final class SalaryMenu {

    private final InputReader input;
    private final SalaryCalculator calculator = new SalaryCalculator();
    private final SalaryDao salaryDao;
    private final SalaryService salaryService;

    public SalaryMenu(InputReader input) {
        this(input, null, null);
    }

    public SalaryMenu(InputReader input, SalaryDao salaryDao) {
        this(input, salaryDao, null);
    }

    public SalaryMenu(InputReader input, SalaryDao salaryDao, SalaryService salaryService) {
        this.input = input;
        this.salaryDao = salaryDao;
        this.salaryService = salaryService;
    }

    public boolean canUseDatabase() {
        return salaryDao != null || salaryService != null;
    }

    public void run() {
        List<MenuItem> items = new ArrayList<>();
        if (salaryDao != null) {
            items.add(new MenuItem("record", "salary.record", this::record));
        }
        items.add(new MenuItem("calculate", "salary.calculate", this::calculate));
        if (salaryDao != null) {
            items.add(new MenuItem("view", "salary.view", this::view));
        }

        while (true) {
            MenuItem selected = new Menu("menu.salary", items, input).select();
            if (selected == null) {
                return;
            }
            selected.action().run();
        }
    }

    /** 管理员：录入、计算并写入 sys_salary。 */
    private void record() {
        int employeeId = input.readInt("salary.employeeIdPrompt", 1, Integer.MAX_VALUE);
        String month = readMonth("salary.monthPrompt");
        SalaryRecord record = readRecord(employeeId, month);

        try {
            calculator.calculate(record);
            salaryDao.insert(record);
            SalaryRecord saved = salaryDao.findByEmpIdAndMonth(employeeId, month);
            SalaryRecord display = saved == null ? record : saved;
            System.out.println(I18n.get("salary.saved", display.getId()));
            System.out.println(SalarySlipFormatter.format(display));
        } catch (IllegalArgumentException exception) {
            System.out.println(I18n.get(
                    "salary.calculationFailed",
                    I18n.get("salary.invalidInput")
            ));
        } catch (ValidationException exception) {
            printValidation(exception);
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

    /** 管理员：按员工数据库 ID + 月份查询一条薪资。 */
    private void view() {
        int employeeId = input.readInt("salary.employeeIdPrompt", 1, Integer.MAX_VALUE);
        String month = readMonth("salary.monthPrompt");
        try {
            SalaryRecord record = salaryDao.findByEmpIdAndMonth(employeeId, month);
            if (record == null) {
                System.out.println(I18n.get("salary.notFound"));
            } else {
                System.out.println(SalarySlipFormatter.format(record));
            }
        } catch (ValidationException exception) {
            printValidation(exception);
        }
    }

    /** 普通员工：只按 Session.empId 查询本人某月薪资；校验与查询在 Service 层。 */
    public void showMySalary(Session session) {
        if (salaryService == null) {
            System.out.println(I18n.get("salary.databaseRequired"));
            return;
        }

        String month = readMonth("salary.monthPrompt");
        try {
            SalaryRecord record = salaryService.findOwnSalary(session, month);
            System.out.println(SalarySlipFormatter.format(record));
        } catch (ValidationException exception) {
            printValidation(exception);
        }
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

    private String readMonth(String promptKey) {
        while (true) {
            String month = input.readLine(promptKey);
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
