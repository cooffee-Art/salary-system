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
 * 纯 Java 控制台入口（程序启动的第一站）。
 *
 * <p>职责：读取本机数据库配置、组装 Service/DAO/Menu、把控制权交给
 * {@link ConsoleApplication}。本类不直接执行 SQL，也不处理菜单交互细节。</p>
 *
 * <p>认证策略：</p>
 * <ul>
 *   <li>MySQL 可用：走 JdbcAuthService 查询 sys_user；</li>
 *   <li>MySQL 不可用：退回 InMemoryAuthService，保证菜单/双语可以演示；</li>
 *   <li>密码为空或占位符：不尝试连接数据库，进入内存演示模式并显示本地化提示。</li>
 * </ul>
 *
 * <p>运行方式：{@code java -cp "out;resources;lib/*" com.salary.console.Main}。</p>
 */
public final class Main {

    private Main() {
    }

    /**
     * 程序入口。使用 try-with-resources 管理 Scanner，确保退出时关闭标准输入。
     * 依赖装配顺序：配置 → 数据库探测 → 员工/薪资/报表菜单 → 认证服务 → 主循环。
     */
    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            InputReader input = new InputReader(scanner);
            // 第 1 步：加载本地配置；配置文件支持 UTF-8 BOM 和自动向上查找。
            DatabaseConfig config = DatabaseConfig.load();
            // 第 2 步：空密码/占位符时跳过数据库探测，避免启动阶段出现误导性的连接错误。
            boolean databaseConfigured = !config.usesPlaceholderPassword();
            DatabaseManager database = new DatabaseManager(config);
            boolean databaseAvailable = databaseConfigured && database.isAvailable();
            // 第 3 步：创建菜单。EmployeeMenu 始终创建；薪资/报表在数据库可用时才注入数据库服务。
            EmployeeMenu employees = new EmployeeMenu(
                    input,
                    new EmployeeService(database),
                    new DepartmentService(database)
            );
            SalaryDao salaryDao = databaseAvailable ? new SalaryDao(database) : null;
            SalaryService salaryService = databaseAvailable ? new SalaryService(database) : null;
            SalaryMenu salaryMenu = new SalaryMenu(input, salaryService);
            ReportMenu reportMenu = salaryDao == null ? null : new ReportMenu(input, salaryDao);
            // 第 4 步：根据密码配置选择 JDBC 登录或内存演示登录，并把启动提示延后到语言选择后显示。
            new ConsoleApplication(
                    input,
                    databaseConfigured ? AuthServiceFactory.create(database) : new InMemoryAuthService(),
                    employees,
                    salaryMenu,
                    reportMenu
            ).setStartupWarning(databaseConfigured ? null : "db.passwordMissing").run();
        } catch (EndOfInputException exception) {
            // 标准输入结束（Ctrl+Z / 重定向文件耗尽）时按正常退出处理，不打印堆栈。
            System.out.println(I18n.get("common.goodbye"));
        } catch (IllegalStateException exception) {
            // 配置读取失败与数据库连接失败使用不同提示；未知运行时异常继续向上抛出。
            if ("db.configError".equals(exception.getMessage())) {
                System.out.println(I18n.get("db.configError"));
            } else {
                System.out.println(I18n.get("db.connectionError"));
            }
        }
    }
}
