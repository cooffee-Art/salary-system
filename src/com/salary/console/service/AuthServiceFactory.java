package com.salary.console.service;

import com.salary.console.db.DatabaseManager;
import com.salary.console.i18n.I18n;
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
            System.out.println(I18n.get("login.backendJdbc"));
            return new JdbcAuthService(database);
        }

        String reason = database.unavailableReason();
        System.out.println(I18n.get("login.backendMemory"));
        if (!reason.isBlank()) {
            System.out.println(I18n.get("login.backendMemoryReason", reason));
        }
        return new InMemoryAuthService();
    }
}
