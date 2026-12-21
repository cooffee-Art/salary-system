package com.salary.console.service;

import com.salary.console.i18n.I18n;
import com.salary.console.model.Role;
import com.salary.console.model.Session;

/**
 * 角色权限拦截。
 *
 * 菜单层按角色裁剪入口只是第一道；
 * 各模块在执行具体动作前仍应调用 require(...)，防止越权调用同一方法。
 *
 * 用法（Ming / Leo 的模块里）：
 *   if (!PermissionGuard.require(session, Permission.MANAGE_EMPLOYEE)) {
 *       return;
 *   }
 *   // 真正的业务逻辑
 */
public final class PermissionGuard {

    private PermissionGuard() {
    }

    /**
     * 拦截并给出双语提示；无权时返回 false，调用方直接 return。
     */
    public static boolean require(Session session, Permission permission) {
        if (isAllowed(session, permission)) {
            return true;
        }
        System.out.println(I18n.get(
                "permission.denied",
                I18n.get(permission.labelKey()),
                I18n.get(session == null ? "role.anonymous" : session.role().labelKey())
        ));
        return false;
    }

    /**
     * 纯判断，便于白盒测试直接验证角色矩阵。
     *
     * @return 会话为空时返回 false；否则按角色与权限点判断
     */
    public static boolean isAllowed(Session session, Permission permission) {
        if (session == null) {
            return false;
        }
        return isAllowed(session.role(), permission);
    }

    /**
     * 权限矩阵的唯一实现：管理类权限只允许 ADMIN，本人信息/本人薪资对所有已登录角色开放。
     * 具体业务仍需结合 Session.empId 判断是否绑定员工。
     */
    public static boolean isAllowed(Role role, Permission permission) {
        if (role == null) {
            return false;
        }
        return switch (permission) {
            case MANAGE_EMPLOYEE, MANAGE_SALARY, VIEW_REPORT -> role == Role.ADMIN;
            case VIEW_OWN_PROFILE -> true;
            case VIEW_OWN_SALARY -> true;
        };
    }
}
