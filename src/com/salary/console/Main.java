package com.salary.console;

import com.salary.console.service.impl.InMemoryAuthService;
import com.salary.console.ui.InputReader;
import com.salary.console.ui.EmployeeMenu;
import com.salary.console.ui.EndOfInputException;
import com.salary.console.config.DatabaseConfig;
import com.salary.console.db.DatabaseManager;
import com.salary.console.i18n.I18n;
import com.salary.console.service.EmployeeService;
import com.salary.console.service.DepartmentService;

import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * 纯 Java 控制台入口。
 *
 * 运行：
 *   java -Dfile.encoding=UTF-8 -cp "out;resources;lib/*" com.salary.console.Main
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            InputReader input = new InputReader(scanner);
            DatabaseManager database = new DatabaseManager(DatabaseConfig.load());
            EmployeeMenu employees = new EmployeeMenu(input, new EmployeeService(database), new DepartmentService(database));
            new ConsoleApplication(input, new InMemoryAuthService(), employees).run();
        } catch (EndOfInputException exception) {
            System.out.println(I18n.get("common.goodbye"));
        } catch (IllegalStateException exception) {
            if (!"db.configError".equals(exception.getMessage())) throw exception;
            System.out.println(I18n.get("db.configError"));
        }
    }
}
