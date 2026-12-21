package com.salary.console.model;

/**
 * 系统角色枚举，与 sys_user.role 的 ENUM 值对应。
 * 角色决定主菜单和 Service 权限检查，不直接决定数据库账号密码。
 */
public enum Role {
    ADMIN,
    EMPLOYEE;

    /** 返回语言包中的角色名 key，例如 role.admin / role.employee。 */
    public String labelKey() {
        return "role." + name().toLowerCase();
    }
}
