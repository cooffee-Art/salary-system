package com.salary.console.dao;

import com.salary.console.model.Role;

/**
 * 从 sys_user 读出的账号信息，只用于登录校验。
 * passwordHash 只在 AuthService 内部使用，不进入 Session。
 */
public record UserRecord(
        int id,
        String username,
        String passwordHash,
        Role role,
        int status,
        Integer empId
) {

    /** 只有 status=1 的账号允许登录；禁用账号与密码错误一样返回登录失败。 */
    public boolean isEnabled() {
        return status == 1;
    }
}
