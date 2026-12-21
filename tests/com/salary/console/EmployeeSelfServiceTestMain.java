package com.salary.console;

import com.salary.console.config.DatabaseConfig;
import com.salary.console.db.DatabaseManager;
import com.salary.console.i18n.I18n;
import com.salary.console.model.*;
import com.salary.console.service.*;
import com.salary.console.service.impl.JdbcAuthService;
import com.salary.console.ui.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.*;
import static com.salary.console.TestSupport.*;

/**
 * 普通员工自助查询集成测试。
 *
 * <p>在导入最新 init.sql 的专用测试库运行；只读示例账号，结束时清理自行新增的员工。
 * 验证真实 JDBC 登录绑定、多账号隔离、未绑定/失效绑定、越权拒绝和控制台只读入口。</p>
 */
public final class EmployeeSelfServiceTestMain {
    /** 先确认测试库名称，再执行账号绑定、隔离和菜单输出断言。 */
    public static void main(String[] args) throws Exception {
        DatabaseManager database = new DatabaseManager(DatabaseConfig.load());
        try (Connection connection = database.getConnection()) {
            if (!connection.getCatalog().startsWith("salary_console_test_"))
                throw new IllegalStateException("Use a dedicated salary_console_test_* database");
        }
        JdbcAuthService auth = new JdbcAuthService(database);
        EmployeeService employees = new EmployeeService(database);
        Session admin = auth.login("admin", "Admin@123").orElseThrow();
        Session lina = auth.login("employee", "User@123").orElseThrow();
        Session zhang = auth.login("zhangwei", "Employee@1").orElseThrow();
        Session former = auth.login("machao", "Employee@1").orElseThrow();
        check(admin.empId() == null, "administrator binding remains empty");
        check(lina.empId().equals(2) && zhang.empId().equals(1) && former.empId().equals(12), "real JDBC bindings");
        check(employees.findOwnProfile(lina).empNo().equals("E002"), "employee sees Lina");
        check(employees.findOwnProfile(zhang).empNo().equals("E001"), "other employee sees Zhang");
        check(employees.findOwnProfile(former).status() == 0, "former employee profile is readable");
        fails("validation.forbidden", () -> employees.findOwnProfile(null));
        fails("validation.forbidden", () -> employees.findOwnProfile(new Session("bad", null, 2)));
        fails("profile.unbound", () -> employees.findOwnProfile(admin));
        for (Integer id : Arrays.asList(null, 0, -1))
            fails("profile.unbound", () -> employees.findOwnProfile(new Session("unbound", Role.EMPLOYEE, id)));
        fails("profile.notFound", () -> employees.findOwnProfile(new Session("stale", Role.EMPLOYEE, Integer.MAX_VALUE)));
        fails("validation.forbidden", () -> employees.find(lina, 1));
        fails("validation.forbidden", () -> employees.search(lina, "", null, 1, 10));
        fails("validation.forbidden", () -> employees.delete(lina, 1));
        check(employees.find(admin, 1).empNo().equals("E001"), "admin detail unaffected");
        check(employees.search(admin, "", null, 1, 100).total() == 13, "baseline data preserved");

        List<Integer> created = new ArrayList<>();
        try {
            String suffix = Long.toUnsignedString(System.nanoTime(), 36);
            Employee draft = new Employee(0, "E900", "Boundary", "M", suffix + "@example.com",
                    "199" + String.format("%08d", Math.floorMod(System.nanoTime(), 100000000)), 1, null, null, 1, null);
            Employee saved = employees.create(admin, draft);
            created.add(saved.id());
            long total = employees.search(admin, "", null, 1, 100).total();
            List<Employee> invalid = List.of(
                    with(saved, "x".repeat(21), saved.name(), saved.email(), saved.phone(), 1, 1),
                    with(saved, saved.empNo(), "x".repeat(51), saved.email(), saved.phone(), 1, 1),
                    with(saved, saved.empNo(), saved.name(), "x".repeat(89) + "@example.com", saved.phone(), 1, 1),
                    with(saved, saved.empNo(), " ", saved.email(), saved.phone(), 1, 1),
                    with(saved, saved.empNo(), saved.name(), "", saved.phone(), 1, 1),
                    with(saved, saved.empNo(), saved.name(), saved.email(), "", 1, 1),
                    with(saved, saved.empNo(), saved.name(), saved.email(), saved.phone(), 0, 1),
                    with(saved, saved.empNo(), saved.name(), saved.email(), saved.phone(), Integer.MAX_VALUE, 1),
                    with(saved, "E901", saved.name(), "lina@example.com", "19800000001", 1, 1),
                    with(saved, "E902", saved.name(), "fresh" + suffix + "@example.com", "13800138001", 1, 1)
            );
            String[] keys = {"validation.tooLong", "validation.tooLong", "validation.tooLong",
                    "validation.fieldRequired", "validation.fieldRequired", "validation.fieldRequired",
                    "validation.fieldRequired", "department.notFound", "employee.duplicate", "employee.duplicate"};
            for (int index = 0; index < invalid.size(); index++) {
                Employee request = invalid.get(index);
                String key = keys[index];
                fails(key, () -> employees.create(admin, request));
                fails(key, () -> employees.update(admin, saved.id(), request));
                check(employees.find(admin, saved.id()).equals(saved), "invalid update leaves employee unchanged");
                check(employees.search(admin, "", null, 1, 100).total() == total, "invalid create leaves count unchanged");
            }
            fails("validation.forbidden", () -> employees.update(lina, saved.id(), saved));
            fails("validation.forbidden", () -> employees.create(lina, saved));
            Employee edge = with(saved, saved.empNo(), "名".repeat(50), "a".repeat(88) + "@example.com", saved.phone(), 1, 0);
            employees.update(admin, saved.id(), edge);
            Employee maximum = employees.find(admin, saved.id());
            check(maximum.name().codePointCount(0, maximum.name().length()) == 50
                    && maximum.email().length() == 100, "exact maximum name/email lengths accepted");
            employees.update(admin, saved.id(), with(maximum, saved.empNo(), "Edited former employee", saved.email(), saved.phone(), 2, 0));
            Employee edited = employees.find(admin, saved.id());
            check(edited.status() == 0 && edited.name().equals("Edited former employee") && edited.deptId() == 2,
                    "editing a former employee does not reactivate them");
            check(employees.findOwnProfile(new Session("own", Role.EMPLOYEE, saved.id())).equals(edited), "profile reflects saved edit");
            verifyMenus(database, employees, auth, lina, zhang);
        } finally {
            // 只清理本测试创建的主键，不触碰原有演示记录与账号。
            try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement("DELETE FROM sys_employee WHERE id=?")) {
                for (int id : created) { statement.setInt(1, id); statement.executeUpdate(); }
            }
        }
        check(employees.search(admin, "", null, 1, 100).total() == 13, "temporary employee cleaned up");
        report("Employee self-service and boundaries");
    }

    /** 基于已有员工生成修改后的测试对象，保持其它字段不变。 */
    private static Employee with(Employee e, String number, String name, String email, String phone, int department, int status) {
        return new Employee(0, number, name, e.gender(), email, phone, department, e.hireDate(), e.leaveDate(), status, null);
    }

    /** 在隔离的测试员工上验证普通员工菜单输出不泄露管理入口或其它账号资料。 */
    private static void verifyMenus(DatabaseManager database, EmployeeService employees, JdbcAuthService auth,
                                    Session lina, Session zhang) {
        String english = console(database, employees, auth, "1\nemployee\nUser@123\n1\n0\n");
        check(english.contains("lina@example.com") && !english.contains("zhangwei@example.com"), "English profile only shows self");
        check(!english.contains("Employee Management") && !english.contains("Employee ID:"), "no management menu or target ID input");
        String chinese = console(database, employees, auth, "2\nzhangwei\nEmployee@1\n1\n0\n");
        check(chinese.contains("我的信息") && chinese.contains("zhangwei@example.com") && !chinese.contains("lina@example.com"), "Chinese profile isolation");
        String switched = console(database, employees, auth, "1\nemployee\nUser@123\n1\n3\n2\n1\n0\n");
        check(switched.contains("My Profile") && switched.contains("我的信息") && switched.contains("lina@example.com"), "switch language and query again");
        String relogin = console(database, employees, auth, "1\nemployee\nUser@123\n1\n4\nzhangwei\nEmployee@1\n1\n0\n");
        check(relogin.indexOf("lina@example.com") < relogin.indexOf("zhangwei@example.com"), "logout/login switches binding");
        String admin = console(database, employees, auth, "1\nadmin\nAdmin@123\n1\n0\n0\n");
        check(admin.contains("Add Employee") && admin.contains("Delete / Mark as Left"), "admin management still opens");
        long before = employees.search(new Session("admin", Role.ADMIN, null), "", null, 1, 100).total();
        String emptyDepartment = console(database, employees, auth,
                "1\nadmin\nAdmin@123\n1\n2\nE950\nEmpty Department\n0\nempty@example.com\n13922220000\n\n0\n0\n");
        check(emptyDepartment.contains("ID must be a positive integer."), "blank department rejected through console");
        check(employees.search(new Session("admin", Role.ADMIN, null), "", null, 1, 100).total() == before,
                "blank department console input saves nothing");
        String longNumber = console(database, employees, auth,
                "1\nadmin\nAdmin@123\n1\n2\n" + "x".repeat(21) + "\n0\n0\n0\n");
        check(longNumber.contains("Employee number must not exceed 20 characters."), "long console input has translated field name");
        check(employees.search(new Session("admin", Role.ADMIN, null), "", null, 1, 100).total() == before,
                "long console input saves nothing");
        for (Locale locale : List.of(Locale.ENGLISH, Locale.SIMPLIFIED_CHINESE)) {
            for (Session session : List.of(new Session("unbound", Role.EMPLOYEE, null),
                    new Session("stale", Role.EMPLOYEE, Integer.MAX_VALUE))) {
                String language = locale.equals(Locale.ENGLISH) ? "1" : "2";
                String output = console(database, employees, (u, p) -> Optional.of(session), language + "\nuser\npass\n1\n0\n");
                I18n.setLocale(locale);
                check(output.contains(I18n.get(session.empId() == null ? "profile.unbound" : "profile.notFound")), "localized missing binding");
                check(!output.contains("lina@example.com") && !output.contains("zhangwei@example.com"), "missing binding leaks no data");
            }
        }
        check(employees.findOwnProfile(lina).id() != employees.findOwnProfile(zhang).id(), "independent sessions remain isolated");
    }

    /** 用指定输入脚本运行 ConsoleApplication 并捕获完整控制台输出。 */
    private static String console(DatabaseManager database, EmployeeService employees, AuthService auth, String script) {
        PrintStream original = System.out;
        Locale originalLocale = I18n.getLocale();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream capture = new PrintStream(output, true, StandardCharsets.UTF_8);
             Scanner scanner = new Scanner(script)) {
            System.setOut(capture);
            InputReader input = new InputReader(scanner);
            new ConsoleApplication(input, auth, new EmployeeMenu(input, employees, new DepartmentService(database))).run();
            return output.toString(StandardCharsets.UTF_8);
        } finally {
            System.setOut(original);
            I18n.setLocale(originalLocale);
        }
    }
}
