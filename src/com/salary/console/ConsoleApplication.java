package com.salary.console;

import com.salary.console.i18n.I18n;
import com.salary.console.model.Role;
import com.salary.console.model.Session;
import com.salary.console.service.AuthService;
import com.salary.console.service.Permission;
import com.salary.console.service.PermissionGuard;
import com.salary.console.ui.EmployeeMenu;
import com.salary.console.ui.InputReader;
import com.salary.console.ui.Menu;
import com.salary.console.ui.MenuItem;
import com.salary.console.ui.ReportMenu;
import com.salary.console.ui.SalaryMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 控制台主流程：启动语言选择 → 登录 → 角色菜单 → 退出登录 / 退出系统。
 *
 * <p>这是整个控制台程序的“调度中心”，但本身不实现员工/薪资业务，也不直接访问 JDBC：
 * 菜单动作通过注入的 Menu 对象委托给 Service/DAO 完成。</p>
 */
public final class ConsoleApplication {

    /** 统一输入封装，读取提示文字和数字重试都在这里完成。 */
    private final InputReader input;
    /** 登录服务：生产环境为 JdbcAuthService，无数据库演示时为 InMemoryAuthService。 */
    private final AuthService authService;
    /** 员工/部门菜单；为 null 表示该模块未装配（测试或精简启动场景）。 */
    private final EmployeeMenu employeeMenu;
    /** 薪资菜单；可以只有试算功能，也可以带完整数据库服务。 */
    private final SalaryMenu salaryMenu;
    /** 部门月度报表菜单；数据库不可用时为 null。 */
    private final ReportMenu reportMenu;
    /** 启动提示 key（如 db.passwordMissing），等语言选择完成后再翻译显示。 */
    private String startupWarningKey;
    /** 主循环开关：登录失败、菜单 EOF、用户选择退出时置为 false。 */
    private boolean running = true;

    /** 两参数构造：供仅验证登录/菜单流程的测试或极简运行使用。 */
    public ConsoleApplication(InputReader input, AuthService authService) {
        this(input, authService, null);
    }

    /** 三参数构造：兼容早期只传入员工菜单的调用方。 */
    public ConsoleApplication(InputReader input, AuthService authService, EmployeeMenu employeeMenu) {
        this(input, authService, employeeMenu, null, null);
    }

    /** 完整构造：注入认证服务和三个业务菜单，保持依赖可替换。 */
    public ConsoleApplication(InputReader input, AuthService authService, EmployeeMenu employeeMenu,
                              SalaryMenu salaryMenu, ReportMenu reportMenu) {
        this.input = input;
        this.authService = authService;
        this.employeeMenu = employeeMenu;
        this.salaryMenu = salaryMenu;
        this.reportMenu = reportMenu;
    }

    /** 在语言选择完成后显示启动提示，确保提示跟随当前语言。 */
    public ConsoleApplication setStartupWarning(String key) {
        this.startupWarningKey = key;
        return this;
    }

    public void run() {
        // 语言选择是程序的第一个界面；输入 0 直接退出，不打印登录界面。
        if (!chooseLanguage()) {
            System.out.println(I18n.get("common.goodbye"));
            return;
        }

        if (startupWarningKey != null) {
            System.out.println(I18n.get(startupWarningKey));
        }

        // 一次登录失败或退出登录后回到登录界面；运行标志可终止整个程序。
        while (running) {
            Session session = login();
            if (session == null) {
                break;
            }
            showMainMenu(session);
        }

        System.out.println(I18n.get("common.goodbye"));
    }

    private boolean chooseLanguage() {
        // 初始界面固定同时显示中英文，因此不依赖当前 Locale 的标题；
        while (true) {
            printBilingualLanguageMenu();
            String choice = input.readLine("startup.select");
            switch (choice) {
                case "0" -> {
                    return false;
                }
                case "1" -> {
                    I18n.setLocale(Locale.ENGLISH);
                    System.out.println(I18n.get("language.changed"));
                    return true;
                }
                case "2" -> {
                    I18n.setLocale(Locale.SIMPLIFIED_CHINESE);
                    System.out.println(I18n.get("language.changed"));
                    return true;
                }
                default -> System.out.println(I18n.get("startup.invalid"));
            }
        }
    }

    /** 启动第一屏：中英文同时显示，不依赖当前 locale。 */
    private void printBilingualLanguageMenu() {
        String separator = "=".repeat(64);
        System.out.println(separator);
        System.out.println(" " + I18n.get("startup.title.en"));
        System.out.println(" " + I18n.get("startup.title.zh"));
        System.out.println(separator);
        System.out.printf(" 1. %s%n", I18n.get("startup.english"));
        System.out.printf(" 2. %s%n", I18n.get("startup.chinese"));
        System.out.printf(" 0. %s%n", I18n.get("startup.exit"));
        System.out.println(separator);
    }

    private Session login() {
        // 用户名输入 0 代表退出程序；密码输入不单独提供退出，避免误解为取消登录。
        System.out.println();
        System.out.println(I18n.get("login.title"));
        System.out.println(I18n.get("login.exitHint"));

        while (running) {
            String username = input.readLine("login.username");
            if ("0".equals(username)) {
                running = false;
                return null;
            }
            String password = input.readLine("login.password");

            // AuthService 负责具体校验方式（JDBC + PBKDF2 或内存演示），主流程只关心 Optional<Session>。
            Optional<Session> session = authService.login(username, password);
            if (session.isPresent()) {
                Session loggedIn = session.get();
                System.out.println(I18n.get(
                        "login.success",
                        loggedIn.username(),
                        I18n.get(loggedIn.role().labelKey())
                ));
                return loggedIn;
            }
            System.out.println(I18n.get("login.failed"));
        }
        return null;
    }

    private void showMainMenu(Session session) {
        boolean loggedIn = true;

        // 每次登录会话独立显示菜单；退出登录只结束内层循环，程序回到登录界面。
        while (running && loggedIn) {
            List<MenuItem> items = new ArrayList<>();

            if (session.role() == Role.ADMIN) {
                // 管理员菜单：权限校验仍在 Service/Guard 中执行，菜单层只是第一道入口裁剪。
                items.add(new MenuItem("employee", "menu.employee", () -> {
                    if (!PermissionGuard.require(session, Permission.MANAGE_EMPLOYEE)) {
                        return;
                    }
                    if (employeeMenu == null) {
                        notImplemented("module.employee");
                    } else {
                        employeeMenu.run(session);
                    }
                }));
                items.add(new MenuItem("salary", "menu.salary", () -> {
                    if (PermissionGuard.require(session, Permission.MANAGE_SALARY)) {
                        if (salaryMenu == null) {
                            notImplemented("module.salary");
                        } else {
                            salaryMenu.run(session);
                        }
                    }
                }));
                items.add(new MenuItem("report", "menu.report", () -> {
                    if (PermissionGuard.require(session, Permission.VIEW_REPORT)) {
                        if (reportMenu == null) {
                            notImplemented("module.report");
                        } else {
                            reportMenu.run();
                        }
                    }
                }));
            } else {
                // 普通员工菜单：只暴露本人信息/薪资，查询使用 Session.empId，不接收员工 ID。
                items.add(new MenuItem("profile", "menu.profile",
                        () -> {
                            if (PermissionGuard.require(session, Permission.VIEW_OWN_PROFILE)) {
                                if (employeeMenu == null) notImplemented("module.profile");
                                else employeeMenu.showMyProfile(session);
                            }
                        }));
                items.add(new MenuItem("my-salary", "menu.mySalary",
                        () -> {
                            if (PermissionGuard.require(session, Permission.VIEW_OWN_SALARY)) {
                                if (salaryMenu == null || !salaryMenu.canUseDatabase()) {
                                    notImplemented("module.mySalary");
                                } else {
                                    salaryMenu.showMySalary(session);
                                }
                            }
                        }));
            }

            items.add(new MenuItem("language", "menu.switchLanguage", () -> {
            }));
            items.add(new MenuItem("logout", "menu.logout", () -> {
            }));

            MenuItem selected = new Menu("menu.main", items, input).select();
            if (selected == null) {
                running = false;
                return;
            }

            switch (selected.id()) {
                case "logout" -> {
                    // 清空当前会话，返回登录界面。
                    loggedIn = false;
                    System.out.println(I18n.get("login.loggedOut"));
                }
                case "language" -> {
                    // 程序内语言切换会立即重建 ResourceBundle；后续提示自动使用新语言。
                    if (!chooseLanguage()) {
                        running = false;
                        return;
                    }
                }
                default -> selected.action().run();
            }
        }
    }

    private void notImplemented(String moduleKey) {
        // 模块对象缺失（数据库不可用或测试注入为空）时的兜底提示，不抛出空指针。
        System.out.println(I18n.get("common.notImplemented", I18n.get(moduleKey)));
    }
}
