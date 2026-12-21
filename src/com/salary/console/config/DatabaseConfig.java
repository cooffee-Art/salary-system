package com.salary.console.config;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 数据库连接配置。
 *
 * 优先级：
 * 1. 环境变量 SALARY_DB_URL / SALARY_DB_USER / SALARY_DB_PASSWORD
 * 2. 兼容旧变量 DB_URL / DB_USER / DB_PASSWORD
 * 3. -Dsalary.db.config 指定的 properties 文件（db.url / db.user / db.password）
 * 4. 从当前工作目录向上查找 database-local.properties / database.properties
 * 5. 默认值
 */
public record DatabaseConfig(String url, String user, String password) {

    /** 默认连接串：无配置文件时使用本机 3306 的 salary_db。 */
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/salary_db"
                    + "?useUnicode=true&characterEncoding=UTF-8"
                    + "&serverTimezone=Asia/Shanghai"
                    + "&useSSL=false&allowPublicKeyRetrieval=true";

    /**
     * 读取本机配置。
     *
     * <p>顺序：环境变量 > 显式 -Dsalary.db.config > 从工作目录向上查找
     * database-local.properties / database.properties > 默认值。</p>
     */
    public static DatabaseConfig load() {
        Properties properties = new Properties();
        Path file = resolveConfigFile();
        if (file != null) {
            try {
                String text = Files.readString(file, StandardCharsets.UTF_8);
                // Windows 记事本/PowerShell 可能写入 UTF-8 BOM；不去掉会让第一个 key 失效。
                if (text.startsWith("\uFEFF")) {
                    text = text.substring(1);
                }
                properties.load(new StringReader(text));
            } catch (IOException exception) {
                throw new IllegalStateException("db.configError", exception);
            }
        }

        return new DatabaseConfig(
                value("SALARY_DB_URL", "DB_URL", properties, "db.url", DEFAULT_URL),
                value("SALARY_DB_USER", "DB_USER", properties, "db.user", "root"),
                value("SALARY_DB_PASSWORD", "DB_PASSWORD", properties, "db.password", "")
        );
    }

    /**
     * 显式 -Dsalary.db.config 优先；否则从 user.dir 开始向上找本机配置文件。
     * 这样在 IDEA 中即使忘记写 VM option，只要工作目录在项目内也能连上数据库。
     */
    private static Path resolveConfigFile() {
        String explicit = System.getProperty("salary.db.config");
        if (explicit != null && !explicit.isBlank()) {
            return Path.of(explicit);
        }

        Path directory = Path.of(System.getProperty("user.dir", ".")).toAbsolutePath();
        for (int depth = 0; depth < 6 && directory != null; depth++) {
            for (String name : new String[]{"database-local.properties", "database.properties"}) {
                Path candidate = directory.resolve(name);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
            directory = directory.getParent();
        }
        return null;
    }

    /**
     * 判断密码是否仍为空或模板占位值。
     *
     * <p>Main 会在启动阶段用这个结果决定是否尝试连库；
     * 避免用 "your_mysql_password" 之类占位值反复连接并掩盖真正配置问题。</p>
     */
    public boolean usesPlaceholderPassword() {
        if (password == null || password.isBlank()) {
            return true;
        }
        String normalized = password.trim().toLowerCase(java.util.Locale.ROOT);
        return "your_mysql_password".equals(normalized)
                || "replace_with_your_local_password".equals(normalized)
                || "change_me".equals(normalized)
                || "changeme".equals(normalized);
    }

    /** 按“环境变量 > 配置文件 > 默认值”的顺序取单个配置项。 */
    private static String value(String environment, String legacyEnvironment,
                                Properties properties, String key, String fallback) {
        String value = System.getenv(environment);
        if (value == null) {
            value = System.getenv(legacyEnvironment);
        }
        return value == null ? properties.getProperty(key, fallback) : value;
    }
}
