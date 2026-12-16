package com.salary.console;

import com.salary.console.config.DatabaseConfig;
import com.salary.console.dao.SalaryDao;
import com.salary.console.db.DatabaseManager;
import com.salary.console.i18n.I18n;
import com.salary.console.service.AuthServiceFactory;
import com.salary.console.service.DepartmentService;
import com.salary.console.service.EmployeeService;
import com.salary.console.service.SalaryService;
import com.salary.console.service.impl.InMemoryAuthService;
import com.salary.console.ui.EmployeeMenu;
import com.salary.console.ui.EndOfInputException;
import com.salary.console.ui.InputReader;
import com.salary.console.ui.ReportMenu;
import com.salary.console.ui.SalaryMenu;

import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * 纯 Java 控制台入口。
 *
 * 认证策略：
 * - MySQL 可用：走 JdbcAuthService 查询 sys_user；
 * - MySQL 不可用：退回 InMemoryAuthService，保证菜单/双语可以演示。
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            InputReader input = new InputReader(scanner);
            DatabaseConfig config = DatabaseConfig.load();
            boolean databaseConfigured = !config.usesPlaceholderPassword();
            DatabaseManager database = new DatabaseManager(config);
            boolean databaseAvailable = databaseConfigured && database.isAvailable();
            EmployeeMenu employees = new EmployeeMenu(
                    input,
                    new EmployeeService(database),
                    new DepartmentService(database)
            );
            SalaryDao salaryDao = databaseAvailable ? new SalaryDao(database) : null;
            SalaryService salaryService = databaseAvailable ? new SalaryService(database) : null;
            SalaryMenu salaryMenu = new SalaryMenu(input, salaryService);
            ReportMenu reportMenu = salaryDao == null ? null : new ReportMenu(input, salaryDao);
            new ConsoleApplication(
                    input,
                    databaseConfigured ? AuthServiceFactory.create(database) : new InMemoryAuthService(),
                    employees,
                    salaryMenu,
                    reportMenu
            ).setStartupWarning(databaseConfigured ? null : "db.passwordMissing").run();
        } catch (EndOfInputException exception) {
            System.out.println(I18n.get("common.goodbye"));
        } catch (IllegalStateException exception) {
            if ("db.configError".equals(exception.getMessage())) {
                System.out.println(I18n.get("db.configError"));
            } else {
                System.out.println(I18n.get("db.connectionError"));
            }
        }
    }
}
