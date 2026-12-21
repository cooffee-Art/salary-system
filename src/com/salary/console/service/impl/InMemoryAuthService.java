package com.salary.console.service.impl;

import com.salary.console.model.Role;
import com.salary.console.model.Session;
import com.salary.console.service.AuthService;

import java.util.Map;
import java.util.Optional;

/**
 * 临时登录实现，仅用于数据库不可用时的演示与离线回归。
 *
 * <p>注意：这是明文演示账号，只用于无 MySQL 环境；生产登录必须走 JdbcAuthService。
 * 账号绑定与 sys_user 保持一致：</p>
 *  - admin / Admin@123 管理员，empId 为空；
 *  - employee / User@123 普通员工，绑定员工 2（李娜）。
 */
public final class InMemoryAuthService implements AuthService {

    private final Map<String, Credential> users = Map.of(
            "admin", new Credential("Admin@123", Role.ADMIN, null),
            "employee", new Credential("User@123", Role.EMPLOYEE, 2)
    );

    /** 登录前先按用户名取凭据，再比较密码；不绑定数据库。 */
    @Override
    public Optional<Session> login(String username, String password) {
        Credential credential = users.get(username);
        if (credential == null || !credential.password().equals(password)) {
            return Optional.empty();
        }
        return Optional.of(new Session(username, credential.role(), credential.empId()));
    }

    /** 内部凭据记录：仅保存演示密码、角色和绑定员工。 */
    private record Credential(String password, Role role, Integer empId) {
    }
}
