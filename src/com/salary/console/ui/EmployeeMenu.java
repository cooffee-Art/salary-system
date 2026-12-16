package com.salary.console.ui;

import com.salary.console.i18n.I18n;
import com.salary.console.model.*;
import com.salary.console.service.DepartmentService;
import com.salary.console.service.EmployeeService;
import com.salary.console.validation.ValidationException;
import com.salary.console.validation.Validator;
import java.util.List;
import java.util.Locale;

/** 员工与部门子菜单；不再创建 Scanner，复用主程序的输入流。 */
public final class EmployeeMenu {
    private final InputReader input;
    private final EmployeeService employees;
    private final DepartmentService departments;

    public EmployeeMenu(InputReader input, EmployeeService employees, DepartmentService departments) {
        this.input = input; this.employees = employees; this.departments = departments;
    }

    public void run(Session session) {
        EmployeeService.requireAdmin(session);
        while (true) {
            MenuItem selected = new Menu("menu.employee", List.of(
                    new MenuItem("search", "employee.search", () -> search(session)),
                    new MenuItem("create", "employee.create", () -> create(session)),
                    new MenuItem("update", "employee.update", () -> update(session)),
                    new MenuItem("delete", "employee.delete", () -> delete(session)),
                    new MenuItem("department", "menu.department", () -> departmentMenu(session)),
                    new MenuItem("language", "menu.switchLanguage", this::switchLanguage)), input).select();
            if (selected == null) return;
            execute(selected.action());
        }
    }

    /** 普通员工只读入口，复用表头和双语字段格式，不显示管理子菜单。 */
    public void showMyProfile(Session session) {
        execute(() -> {
            Employee employee = employees.findOwnProfile(session);
            System.out.println(I18n.get("menu.profile"));
            System.out.println(I18n.get("employee.header"));
            showEmployee(employee);
        });
    }

    private void search(Session session) {
        String keyword = input.readLine("employee.keyword");
        showDepartments(session);
        String department = input.readLine("employee.filterDepartment");
        Integer deptId = department.isBlank() ? null : Validator.positiveId(department);
        int page = 1;
        while (true) {
            EmployeePage result = employees.search(session, keyword, deptId, page, 10);
            System.out.println(I18n.get("employee.page", result.page(), result.pages(), result.total()));
            if (result.records().isEmpty()) System.out.println(I18n.get("employee.empty"));
            else {
                System.out.println(I18n.get("employee.header"));
                result.records().forEach(this::showEmployee);
            }
            int action = input.readInt("employee.pageAction", 0, 2);
            if (action == 0) return;
            if (action == 1 && page < result.pages()) page++;
            if (action == 2 && page > 1) page--;
        }
    }

    private void create(Session session) {
        Employee request = readEmployee(session, 0);
        if (request == null) return;
        Employee saved = employees.create(session, request);
        System.out.println(I18n.get("employee.created", saved.id()));
    }

    private void update(Session session) {
        int id = Validator.positiveId(input.readLine("employee.idPrompt"));
        showEmployee(employees.find(session, id));
        System.out.println(I18n.get("employee.replaceHint"));
        Employee request = readEmployee(session, id);
        if (request == null) return;
        employees.update(session, id, request);
        System.out.println(I18n.get("employee.updated"));
    }

    private void delete(Session session) {
        int id = Validator.positiveId(input.readLine("employee.idPrompt"));
        showEmployee(employees.find(session, id));
        if (input.readInt("common.confirm", 0, 1) == 0) return;
        boolean retired = employees.delete(session, id);
        System.out.println(I18n.get(retired ? "employee.retired" : "employee.deleted"));
    }

    private Employee readEmployee(Session session, int excludedId) {
        String empNo = readEmpNo(session, excludedId);
        if (empNo == null) return null;
        String name = Validator.name(input.readLine("employee.namePrompt"));
        int gender = input.readInt("employee.genderPrompt", 0, 2);
        String email = Validator.email(input.readLine("employee.emailPrompt"));
        String phone = Validator.phone(input.readLine("employee.phonePrompt"));
        showDepartments(session);
        int department = Validator.positiveId(input.readLine("employee.departmentPrompt"));
        var hireDate = Validator.date(input.readLine("employee.datePrompt"));
        var leaveDate = Validator.date(input.readLine("employee.leaveDatePrompt"));
        int status = input.readInt("employee.statusPrompt", 0, 1);
        return new Employee(0, empNo, name, gender == 0 ? null : gender == 1 ? "M" : "F",
                email, phone, department, hireDate, leaveDate, status, null);
    }

    /** 工号输入后立即查重；输入 0 返回上级菜单，避免重复输入陷入死循环。 */
    private String readEmpNo(Session session, int excludedId) {
        while (true) {
            String raw = input.readLine("employee.empNoPrompt");
            if ("0".equals(raw)) {
                System.out.println(I18n.get("employee.empNo.cancelled"));
                return null;
            }
            String empNo;
            try {
                empNo = Validator.empNo(raw);
            } catch (ValidationException exception) {
                printValidation(exception);
                continue;
            }
            if (employees.existsByEmpNo(session, empNo, excludedId)) {
                System.out.println(I18n.get("employee.empNo.duplicate", empNo));
                System.out.println(I18n.get("employee.empNo.promptAgain"));
                continue;
            }
            return empNo;
        }
    }

    private void showEmployee(Employee employee) {
        String gender = switch (employee.gender() == null ? "" : employee.gender()) {
            case "M", "男" -> I18n.get("employee.male");
            case "F", "女" -> I18n.get("employee.female");
            default -> "-";
        };
        System.out.printf("%d | %s | %s | %s | %s | %s | %s | %s | %s | %s%n",
                employee.id(), employee.empNo(), employee.name(), gender, employee.email(), employee.phone(),
                employee.deptName() == null ? "-" : employee.deptName(),
                employee.hireDate() == null ? "-" : employee.hireDate(),
                employee.leaveDate() == null ? "-" : employee.leaveDate(),
                I18n.get(employee.status() == 1 ? "employee.active" : "employee.inactive"));
    }

    private void departmentMenu(Session session) {
        while (true) {
            MenuItem selected = new Menu("menu.department", List.of(
                    new MenuItem("list", "department.list", () -> showDepartments(session)),
                    new MenuItem("create", "department.create", () -> {
                        int id = departments.create(session, input.readLine("department.namePrompt"));
                        System.out.println(I18n.get("department.created", id));
                    }),
                    new MenuItem("update", "department.update", () -> {
                        int id = Validator.positiveId(input.readLine("department.idPrompt"));
                        departments.update(session, id, input.readLine("department.namePrompt"));
                        System.out.println(I18n.get("department.updated"));
                    }),
                    new MenuItem("delete", "department.delete", () -> {
                        int id = Validator.positiveId(input.readLine("department.idPrompt"));
                        if (input.readInt("common.confirm", 0, 1) == 1) {
                            departments.delete(session, id);
                            System.out.println(I18n.get("department.deleted"));
                        }
                    })), input).select();
            if (selected == null) return;
            execute(selected.action());
        }
    }

    private void showDepartments(Session session) {
        List<Department> result = departments.list(session);
        System.out.println(I18n.get("department.header"));
        if (result.isEmpty()) System.out.println(I18n.get("department.empty"));
        result.forEach(department -> System.out.printf("%d | %s%n", department.id(), department.deptName()));
    }

    private void switchLanguage() {
        int choice = input.readInt("employee.languagePrompt", 1, 2);
        I18n.setLocale(choice == 1 ? Locale.ENGLISH : Locale.SIMPLIFIED_CHINESE);
        System.out.println(I18n.get("language.changed"));
    }

    private void execute(Runnable action) {
        try { action.run(); }
        catch (ValidationException exception) { printValidation(exception); }
    }

    private void printValidation(ValidationException exception) {
        Object[] arguments = exception.arguments();
        // 字段名本身也是 key，要随当前语言翻译。
        for (int index = 0; index < arguments.length; index++)
            if (arguments[index] instanceof String key) arguments[index] = I18n.get(key);
        System.out.println(I18n.get(exception.key(), arguments));
    }
}
