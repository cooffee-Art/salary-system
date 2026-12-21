package com.salary.console.ui;

import com.salary.console.i18n.I18n;
import com.salary.console.model.*;
import com.salary.console.service.DepartmentService;
import com.salary.console.service.EmployeeService;
import com.salary.console.validation.ValidationException;
import com.salary.console.validation.Validator;
import java.util.List;
import java.util.Locale;

/**
 * 员工与部门子菜单。
 *
 * <p>本类只负责控制台交互和输出排版：所有输入通过共享 InputReader，
 * 业务/权限/事务交给 EmployeeService / DepartmentService。
 * 所有 ValidationException 在 {@link #execute(Runnable)} 中统一转换成当前语言提示。</p>
 */
public final class EmployeeMenu {
    private final InputReader input;
    private final EmployeeService employees;
    private final DepartmentService departments;

    public EmployeeMenu(InputReader input, EmployeeService employees, DepartmentService departments) {
        this.input = input; this.employees = employees; this.departments = departments;
    }

    /** 管理员员工管理菜单；退出到主菜单由 Menu.select() 返回 null 处理。 */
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

    /**
     * 新增员工：先读取并即时校验工号，输入 0 返回；再读取剩余字段。
     * 如果工号在读取阶段被取消，方法直接返回，不调用 Service。
     */
    private void create(Session session) {
        Employee request = readEmployee(session, 0);
        if (request == null) return;
        Employee saved = employees.create(session, request);
        System.out.println(I18n.get("employee.created", saved.id()));
    }

    /** 修改员工：先显示旧资料，再重新读取完整资料；读取阶段同样支持工号 0 取消。 */
    private void update(Session session) {
        int id = Validator.positiveId(input.readLine("employee.idPrompt"));
        showEmployee(employees.find(session, id));
        System.out.println(I18n.get("employee.replaceHint"));
        Employee request = readEmployee(session, id);
        if (request == null) return;
        employees.update(session, id, request);
        System.out.println(I18n.get("employee.updated"));
    }

    /** 删除前展示员工资料并二次确认；Service 决定物理删除还是离职保留。 */
    private void delete(Session session) {
        int id = Validator.positiveId(input.readLine("employee.idPrompt"));
        showEmployee(employees.find(session, id));
        if (input.readInt("common.confirm", 0, 1) == 0) return;
        boolean retired = employees.delete(session, id);
        System.out.println(I18n.get(retired ? "employee.retired" : "employee.deleted"));
    }

    /**
     * 读取一条员工资料。excludedId 用于更新时排除自己：
     * - 0 表示新增；
     * - 当前员工 ID 表示修改。
     */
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

    /**
     * 工号输入后立即查重；输入 0 返回上级菜单，避免重复输入陷入死循环。
     *
     * <p>校验顺序：0 取消 → Validator.empNo 格式 → existsByEmpNo 唯一性。
     * 重复时打印本地化提示并继续停留在工号输入，不会进入姓名输入。</p>
     */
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

    /** 输出一条员工记录；M/F 和旧数据男/女都兼容，缺省日期显示为短横线。 */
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

    /** 部门管理子菜单：查询/新增/修改/删除，破坏性操作带确认。 */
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

    /** 打印部门列表，供员工表单和部门管理复用。 */
    private void showDepartments(Session session) {
        List<Department> result = departments.list(session);
        System.out.println(I18n.get("department.header"));
        if (result.isEmpty()) System.out.println(I18n.get("department.empty"));
        result.forEach(department -> System.out.printf("%d | %s%n", department.id(), department.deptName()));
    }

    /** 切换语言后当前菜单后续提示立即使用新 Locale。 */
    private void switchLanguage() {
        int choice = input.readInt("employee.languagePrompt", 1, 2);
        I18n.setLocale(choice == 1 ? Locale.ENGLISH : Locale.SIMPLIFIED_CHINESE);
        System.out.println(I18n.get("language.changed"));
    }

    /** 统一捕获 ValidationException 并转成当前语言文案，菜单循环继续。 */
    private void execute(Runnable action) {
        try { action.run(); }
        catch (ValidationException exception) { printValidation(exception); }
    }

    /** 把异常参数里的字段 key 也翻译成当前语言，再格式化整句提示。 */
    private void printValidation(ValidationException exception) {
        Object[] arguments = exception.arguments();
        // 字段名本身也是 key，要随当前语言翻译。
        for (int index = 0; index < arguments.length; index++)
            if (arguments[index] instanceof String key) arguments[index] = I18n.get(key);
        System.out.println(I18n.get(exception.key(), arguments));
    }
}
