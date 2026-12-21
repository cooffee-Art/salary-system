package com.salary.console.service;

import com.salary.console.model.Session;

import java.util.Optional;

/**
 * 登录服务接口。
 *
 * <p>两个实现：{@code JdbcAuthService} 查询 sys_user 并用 PBKDF2 校验；
 * {@code InMemoryAuthService} 用于无数据库演示/离线回归。主流程只依赖本接口，
 * 所以切换认证实现不会影响 ConsoleApplication。</p>
 */
public interface AuthService {

    /** 校验用户名和密码；成功返回带角色/员工绑定的 Session，失败返回 empty。 */
    Optional<Session> login(String username, String password);
}
