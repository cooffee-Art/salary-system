package com.salary.console.service;

import com.salary.console.db.DatabaseManager;
import com.salary.console.service.impl.InMemoryAuthService;
import com.salary.console.service.impl.JdbcAuthService;

/**
 * 登录服务工厂：优先使用真实数据库，数据库不可用时退回内存演示账号。
 */
public final class AuthServiceFactory {

    private AuthServiceFactory() {
    }

    public static AuthService create(DatabaseManager database) {
        if (database.isAvailable()) {
            return new JdbcAuthService(database);
        }
        return new InMemoryAuthService();
    }
}
