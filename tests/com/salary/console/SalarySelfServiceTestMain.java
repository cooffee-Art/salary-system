package com.salary.console;

import com.salary.console.config.DatabaseConfig;
import com.salary.console.db.DatabaseManager;
import com.salary.console.model.Role;
import com.salary.console.model.Session;
import com.salary.console.salary.model.SalaryRecord;
import com.salary.console.service.Permission;
import com.salary.console.service.PermissionGuard;
import com.salary.console.service.SalaryService;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.sql.Connection;

import static com.salary.console.TestSupport.check;
import static com.salary.console.TestSupport.fails;
import static com.salary.console.TestSupport.report;

/**
 * P1「我的薪资」自服务集成测试。
 *
 * <p>只读测试，不修改数据库；依赖 {@code sql/init.sql} 的演示数据：</p>
 * <ul>
 *   <li>zhangwei → empId=1，E001 张伟，2024-09 实发 9935.02</li>
 *   <li>employee → empId=2，E002 李娜，2024-09 实发 8350.00</li>
 *   <li>admin → empId=null（未绑定员工）</li>
 * </ul>
 *
 * <p>只能在名称以 {@code salary_console_test_} 开头的专用测试库运行。</p>
 */
public final class SalarySelfServiceTestMain {

    private static final String MONTH = "2024-09";

    /** 验证真实账号绑定、只读隔离和 SalaryService 的自助方法签名。 */
    public static void main(String[] args) throws Exception {
        DatabaseManager database = new DatabaseManager(DatabaseConfig.load());
        try (Connection connection = database.getConnection()) {
            if (!connection.getCatalog().startsWith("salary_console_test_")) {
                throw new IllegalStateException("Use a dedicated salary_console_test_* database");
            }
        }

        Session zhangwei = new Session("zhangwei", Role.EMPLOYEE, 1);
        Session employee = new Session("employee", Role.EMPLOYEE, 2);
        Session admin = new Session("admin", Role.ADMIN, null);
        Session unbound = new Session("unbound", Role.EMPLOYEE, null);

        SalaryService service = new SalaryService(database);

        // 1) 正常场景：zhangwei 只能查到自己的 E001
        SalaryRecord own = service.findOwnSalary(zhangwei, MONTH);
        check(own != null, "zhangwei finds own salary");
        check(own.getEmployeeId() == 1, "zhangwei maps to employee 1");
        check("E001".equals(own.getEmpId()), "zhangwei sees emp_no E001");
        check("张伟".equals(own.getEmpName()), "zhangwei sees name 张伟");
        check(new BigDecimal("9935.02").compareTo(own.getActualSalary()) == 0,
                "zhangwei actual pay is 9935.02");

        // 2) 越权防御：不同会话只能得到各自的记录；方法签名不接受员工 ID
        SalaryRecord other = service.findOwnSalary(employee, MONTH);
        check(other.getEmployeeId() == 2, "employee maps to employee 2");
        check("E002".equals(other.getEmpId()), "employee sees emp_no E002");
        check(!own.getEmpId().equals(other.getEmpId()), "different sessions cannot see each other's record");
        check(!acceptsEmployeeIdParameter(), "findOwnSalary must not accept employee id");

        // 3) 未绑定员工
        fails("profile.unbound", () -> service.findOwnSalary(unbound, MONTH));

        // 4) 空数据与非法月份
        fails("salary.notFound", () -> service.findOwnSalary(zhangwei, "1999-01"));
        fails("salary.invalidMonth", () -> service.findOwnSalary(zhangwei, "2024-13"));

        // 5) 权限隔离：管理员可用管理功能，普通员工不能进入管理菜单
        check(PermissionGuard.isAllowed(admin, Permission.MANAGE_EMPLOYEE),
                "admin can open employee management");
        check(PermissionGuard.isAllowed(admin, Permission.MANAGE_SALARY),
                "admin can open salary management");
        check(PermissionGuard.isAllowed(admin, Permission.VIEW_REPORT),
                "admin can open department report");
        check(!PermissionGuard.isAllowed(zhangwei, Permission.MANAGE_EMPLOYEE),
                "employee cannot open employee management");
        check(!PermissionGuard.isAllowed(zhangwei, Permission.MANAGE_SALARY),
                "employee cannot open salary management");
        check(!PermissionGuard.isAllowed(zhangwei, Permission.VIEW_REPORT),
                "employee cannot open department report");
        check(PermissionGuard.isAllowed(zhangwei, Permission.VIEW_OWN_SALARY),
                "employee can view own salary");

        // 6) 管理员：真实 admin 未绑定员工 → profile.unbound；
        //    若管理员账号绑定了员工，角色本身不阻止查询本人薪资。
        fails("profile.unbound", () -> service.findOwnSalary(admin, MONTH));
        SalaryRecord boundAdmin = service.findOwnSalary(
                new Session("admin", Role.ADMIN, 1), MONTH);
        check(boundAdmin.getEmployeeId() == 1, "bound admin can query own salary");

        report("Salary self-service");
    }

    /** findOwnSalary 只应接受 Session + month，不能出现裸员工 ID 参数。 */
    private static boolean acceptsEmployeeIdParameter() {
        for (Method method : SalaryService.class.getMethods()) {
            if (!"findOwnSalary".equals(method.getName())) {
                continue;
            }
            for (Class<?> type : method.getParameterTypes()) {
                if (type == int.class || type == Integer.class) {
                    return true;
                }
            }
        }
        return false;
    }
}
