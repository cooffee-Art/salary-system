package com.salary.console.service.impl;

import com.salary.console.dao.UserDao;
import com.salary.console.dao.UserRecord;
import com.salary.console.db.DatabaseManager;
import com.salary.console.model.Session;
import com.salary.console.security.PasswordHasher;
import com.salary.console.service.AuthService;

import java.sql.SQLException;
import java.util.Optional;

/**
 * 基于 MySQL 的登录实现。
 *
 * <p>校验顺序：查用户 → 检查 status → PBKDF2 哈希比对 → 返回 Session。
 * 用户名不存在与密码错误对外使用同一句提示，避免账号探测。</p>
 *
 * <p>Session 只保存 username/role/empId，不保存 passwordHash；
 * 数据库异常包装成 IllegalStateException 交给 Main 统一显示连接错误。</p>
 */
public final class JdbcAuthService implements AuthService {

    private final UserDao userDao;

    /** 由 DatabaseManager 创建 UserDao，主程序使用这个构造。 */
    public JdbcAuthService(DatabaseManager database) {
        this(new UserDao(database));
    }

    /** 测试可注入自定义 UserDao。 */
    public JdbcAuthService(UserDao userDao) {
        this.userDao = userDao;
    }

    /** 数据库登录主逻辑；空用户名/空密码直接拒绝。 */
    @Override
    public Optional<Session> login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            return Optional.empty();
        }

        Optional<UserRecord> found;
        try {
            found = userDao.findByUsername(username.trim());
        } catch (SQLException exception) {
            throw new IllegalStateException("query sys_user failed: " + exception.getMessage(), exception);
        }

        if (found.isEmpty()) {
            return Optional.empty();
        }

        UserRecord user = found.get();
        if (!user.isEnabled()) {
            return Optional.empty();
        }
        if (!PasswordHasher.verify(password, user.passwordHash())) {
            return Optional.empty();
        }

        return Optional.of(new Session(user.username(), user.role(), user.empId()));
    }
}
