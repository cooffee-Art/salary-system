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
 * 控制台主流程：语言选择 → 登录 → 角色菜单 → 退出登录 / 退出系统。
 */
public final class ConsoleApplication {

    private final InputReader input;
    private final AuthService authService;
    private final EmployeeMenu employeeMenu;
    private final SalaryMenu salaryMenu;
    private final ReportMenu reportMenu;
    private String startupWarningKey;
    private boolean running = true;

    public ConsoleApplication(InputReader input, AuthService authService) {
        this(input, authService, null);
    }

    public ConsoleApplication(InputReader input, AuthService authService, EmployeeMenu employeeMenu) {
        this(input, authService, employeeMenu, null, null);
    }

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
        if (!chooseLanguage()) {
            System.out.println(I18n.get("common.goodbye"));
            return;
        }

        if (startupWarningKey != null) {
            System.out.println(I18n.get(startupWarningKey));
        }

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
        MenuItem selected = new Menu(
                "language.title",
                List.of(
                        new MenuItem("lang-en", "language.english", () -> {
                        }),
                        new MenuItem("lang-zh", "language.chinese", () -> {
                        })
                ),
                input
        ).select();

        if (selected == null) {
            return false;
        }

        if ("lang-en".equals(selected.id())) {
            I18n.setLocale(Locale.ENGLISH);
        } else {
            I18n.setLocale(Locale.SIMPLIFIED_CHINESE);
        }
        System.out.println(I18n.get("language.changed"));
        return true;
    }

    private Session login() {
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

        while (running && loggedIn) {
            List<MenuItem> items = new ArrayList<>();

            if (session.role() == Role.ADMIN) {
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
                    loggedIn = false;
                    System.out.println(I18n.get("login.loggedOut"));
                }
                case "language" -> {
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
        System.out.println(I18n.get("common.notImplemented", I18n.get(moduleKey)));
    }
}
