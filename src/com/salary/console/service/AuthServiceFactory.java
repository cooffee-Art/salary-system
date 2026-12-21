package com.salary.console.service;

import com.salary.console.db.DatabaseManager;
import com.salary.console.service.impl.InMemoryAuthService;
import com.salary.console.service.impl.JdbcAuthService;

/**
 * 登录服务工厂：优先使用真实数据库，数据库不可用时退回内存演示账号。
 *
 * <p>这里做一次轻量连接探测，只影响认证实现选择；
 * 员工/薪资菜单是否启用 JDBC 由 Main 的 databaseAvailable 决定。</p>
 */
public final class AuthServiceFactory {

    private AuthServiceFactory() {
    }

    /** 探测数据库并返回对应认证实现；无数据库时返回内存演示实现。 */
    public static AuthService create(DatabaseManager database) {
        if (database.isAvailable()) {
            return new JdbcAuthService(database);
        }
        return new InMemoryAuthService();
    }
}
